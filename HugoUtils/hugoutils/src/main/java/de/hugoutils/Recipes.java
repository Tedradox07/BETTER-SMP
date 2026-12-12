package de.hugoutils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Löst Vanilla-Rezepte aus den JSON-Dateien im Client-Jar bis zu Grundrohstoffen auf. */
public final class Recipes {
    private static final Set<String> BASE = Set.of("iron_ingot", "gold_ingot", "copper_ingot", "netherite_ingot",
            "diamond", "emerald", "redstone", "lapis_lazuli", "coal", "quartz", "amethyst_shard", "wheat",
            "slime_ball", "raw_iron", "raw_gold", "raw_copper", "bone_meal", "gunpowder", "leather", "string",
            "clay_ball", "snowball", "glowstone_dust", "nether_wart", "resin_clump", "iron_nugget", "gold_nugget");
    private static final Map<String, Recipe> CACHE = new HashMap<>();

    private record Recipe(int count, List<String> ingredients) {}

    private Recipes() {}

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    private static JsonObject read(String resource) {
        InputStream in = Minecraft.class.getResourceAsStream(resource);
        if (in == null) return null;
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    private static String ingredient(JsonElement e) {
        if (e.isJsonArray()) return ingredient(e.getAsJsonArray().get(0));
        if (e.isJsonPrimitive()) return e.getAsString();
        JsonObject o = e.getAsJsonObject();
        return o.has("item") ? o.get("item").getAsString() : "#" + o.get("tag").getAsString();
    }

    private static Recipe load(String id) {
        if (CACHE.containsKey(id)) return CACHE.get(id);
        Recipe result = null;
        JsonObject o = id.startsWith("#") || BASE.contains(path(id)) ? null
                : read("/data/minecraft/recipe/" + path(id) + ".json");
        if (o != null) {
            try {
                List<String> in = new ArrayList<>();
                if (o.has("pattern")) {
                    JsonObject key = o.getAsJsonObject("key");
                    for (JsonElement row : o.getAsJsonArray("pattern")) {
                        for (char c : row.getAsString().toCharArray()) {
                            if (c != ' ') in.add(ingredient(key.get(String.valueOf(c))));
                        }
                    }
                } else if (o.has("ingredients")) {
                    for (JsonElement e : o.getAsJsonArray("ingredients")) in.add(ingredient(e));
                }
                JsonObject res = o.getAsJsonObject("result");
                if (!in.isEmpty() && res != null) {
                    result = new Recipe(res.has("count") ? res.get("count").getAsInt() : 1, in);
                }
            } catch (Exception ignored) {
                result = null;
            }
        }
        CACHE.put(id, result);
        return result;
    }

    /** Alle Item-IDs, die eine Zutat (Item oder #Tag) erfüllen. */
    public static List<String> options(String ingredient) {
        List<String> out = new ArrayList<>();
        collect(ingredient, out, 0);
        return out;
    }

    private static void collect(String ingredient, List<String> out, int depth) {
        if (!ingredient.startsWith("#")) {
            out.add(ingredient);
            return;
        }
        if (depth > 5) return;
        JsonObject tag = read("/data/minecraft/tags/item/" + path(ingredient) + ".json");
        if (tag == null) return;
        for (JsonElement e : tag.getAsJsonArray("values")) {
            collect(e.isJsonPrimitive() ? e.getAsString() : e.getAsJsonObject().get("id").getAsString(), out, depth + 1);
        }
    }

    /** Fehlende Grundrohstoffe für die Ziele, abzüglich Zwischenprodukten aus dem Inventar. */
    public static Map<String, Integer> resolve(Map<String, Integer> targets, Map<String, Integer> inventory) {
        Map<String, Integer> pool = new HashMap<>(inventory);
        Map<String, Integer> surplus = new HashMap<>();
        Map<String, Integer> need = new LinkedHashMap<>();
        targets.forEach((id, n) -> expand(id, n, pool, surplus, need, new HashSet<>()));
        return need;
    }

    private static void expand(String id, int amount, Map<String, Integer> pool, Map<String, Integer> surplus,
                               Map<String, Integer> need, Set<String> seen) {
        Recipe r = load(id);
        if (r == null || seen.contains(id) || seen.size() > 12) {
            need.merge(id, amount, Integer::sum);
            return;
        }
        for (Map<String, Integer> source : List.of(surplus, pool)) {
            // Fertige Ziel-Items selbst werden mitgezählt, Zwischenprodukte ebenso.
            int have = Math.min(amount, source.getOrDefault(id, 0));
            if (have > 0) {
                source.merge(id, -have, Integer::sum);
                amount -= have;
            }
        }
        if (amount <= 0) return;
        int crafts = (amount + r.count() - 1) / r.count();
        surplus.merge(id, crafts * r.count() - amount, Integer::sum);
        Map<String, Integer> grouped = new LinkedHashMap<>();
        for (String in : r.ingredients()) grouped.merge(in, crafts, Integer::sum);
        seen.add(id);
        grouped.forEach((in, n) -> expand(in, n, pool, surplus, need, seen));
        seen.remove(id);
    }
}
