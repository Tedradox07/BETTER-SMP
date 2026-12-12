package de.hugoutils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Alle lokal gespeicherten Daten (config/hugoutils/*.json). */
public final class Store {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class Tracker {
        public String item;
        public double x = 0.01, y = 0.4;
        public int textColor = 0xFFFFFFFF, bgColor = 0xAA1E1E1E, borderColor = 0xFF4A77E5;
        public boolean shulkers = true;
    }

    public static class Target {
        public String item;
        public int amount;
        public Target(String item, int amount) { this.item = item; this.amount = amount; }
    }

    public static class Alert {
        public String item;
        public double price;
        public Alert(String item, double price) { this.item = item; this.price = price; }
    }

    public static class Quick {
        public String label, command;
        public Quick(String label, String command) { this.label = label; this.command = command; }
    }

    public static class Receipt {
        public long time;
        public String type, player, item, amount, raw;
    }

    public static class Point {
        public long t;
        public double p;
        public boolean order;
        public Point(long t, double p, boolean order) { this.t = t; this.p = p; this.order = order; }
    }

    public static class Chest {
        public String server, dimension;
        public int x, y, z;
        public long seen;
        public Map<String, Integer> items = new HashMap<>();
    }

    public static class Config {
        public Map<String, JsonObject> modules = new HashMap<>();
        public Map<String, double[]> hud = new HashMap<>();
        public List<Tracker> trackers = new ArrayList<>();
        public List<Target> targets = new ArrayList<>();
        public List<Alert> alerts = new ArrayList<>();
        public List<Quick> quick = new ArrayList<>(List.of(new Quick("Auktionshaus", "ah"), new Quick("Orders", "orders"),
                new Quick("Home", "home"), new Quick("Enderkiste", "ec"), new Quick("Spawn", "spawn")));
        public Set<Integer> lockedSlots = new HashSet<>();
    }

    public static class Market { public Map<String, List<Point>> items = new HashMap<>(); }
    public static class Receipts { public List<Receipt> list = new ArrayList<>(); }
    public static class Chests { public Map<String, Chest> map = new HashMap<>(); }

    public static Config config = new Config();
    public static Market market = new Market();
    public static Receipts receipts = new Receipts();
    public static Chests chests = new Chests();
    private static final Set<String> dirty = new HashSet<>();

    private Store() {}

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("hugoutils");
    }

    private static <T> T read(String name, Class<T> type, T fallback) {
        Path file = dir().resolve(name + ".json");
        if (!Files.exists(file)) return fallback;
        try {
            T value = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), type);
            return value != null ? value : fallback;
        } catch (Exception e) {
            // Defekte Datei sichern statt überschreiben.
            try {
                Files.move(file, dir().resolve(name + ".broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                HugoUtils.LOG.warn("Konnte {} nicht sichern", name);
            }
            return fallback;
        }
    }

    public static void load() {
        config = read("config", Config.class, config);
        market = read("market", Market.class, market);
        receipts = read("receipts", Receipts.class, receipts);
        chests = read("chests", Chests.class, chests);
    }

    public static void dirty(String name) {
        dirty.add(name);
    }

    public static void flush() {
        if (dirty.isEmpty()) return;
        for (String name : dirty) {
            Object value = switch (name) {
                case "market" -> market;
                case "receipts" -> receipts;
                case "chests" -> chests;
                default -> config;
            };
            try {
                Files.createDirectories(dir());
                Path tmp = dir().resolve(name + ".tmp");
                Files.writeString(tmp, GSON.toJson(value), StandardCharsets.UTF_8);
                Files.move(tmp, dir().resolve(name + ".json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                HugoUtils.LOG.warn("Speichern fehlgeschlagen: {}", name, e);
            }
        }
        dirty.clear();
    }
}
