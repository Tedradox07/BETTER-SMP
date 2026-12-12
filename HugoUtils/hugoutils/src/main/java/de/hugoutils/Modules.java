package de.hugoutils;

import de.hugoutils.HudModule.Line;
import de.hugoutils.Module.Setting;
import de.hugoutils.ui.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Definition und Logik der 18 Module. */
public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static final List<HudModule> HUDS = new ArrayList<>();

    public static Module stock, unitPrice, chestIndex, clickProtect, confirmDisconnect, smartChat, invHelper, priceAlert, quickActions;
    public static Module itemHud;
    public static HudModule receipt, antiBreak, pvp, shopping, farm, shield, coords;
    private static Module shulker;

    public static Setting upColor, downColor, chartColor, unitColor, shulkerColor, highlightColor, lockColor,
            quickTile, quickBorder, chatActive, chatIdle, chatText, ahKeywords, orderKeywords, priceLimit,
            chatTrade, chatClan, chatMsg, alertBg, alertText, searchBar;
    private static Setting durability, breakSound, breakCooldown, gappleSeconds, slimeSeed, receiptLines,
            patternSell, patternBuy, patternPayOut, patternPayIn, shoppingLines;

    private static final String PREFIX = "(?i)^(?:\\[[^\\]]*\\]\\s*|[^\\p{L}\\p{N}\\s\\[]+\\s*)*";
    private static final String AMOUNT = "\\$?\\s?(?<amount>\\d[\\d.,]*\\s?[kmb]?)\\s?\\$?";

    private static long lastBreakSound, gappleUntil, bannerUntil, farmStarted, farmElapsed;
    private static String banner = "";
    private static boolean farmRunning, wasEating;
    private static int eatCount;
    private static final Map<String, Integer> farmGained = new HashMap<>();
    private static Map<String, Integer> lastInventory;
    private static final Map<String, float[]> cooldowns = new HashMap<>();
    private static final Map<String, Long> alerted = new HashMap<>();

    private Modules() {}

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static <T extends Module> T reg(T m) {
        ALL.add(m);
        if (m instanceof HudModule h) HUDS.add(h);
        return m;
    }

    private static Module plain(String id, String title, String desc, String icon) {
        return reg(new Module(id, title, desc, "minecraft:" + icon));
    }

    private static HudModule hud(String id, String title, String desc, String icon, double x, double y, HudModule.Content c) {
        return reg(new HudModule(id, title, desc, "minecraft:" + icon, x, y, c));
    }

    public static void init() {
        stock = plain("stock", "STOCK MARKET", "Preisverlauf aus AH\nund Orders als Chart", "paper");
        stock.category("HOTKEYS");
        stock.key("OPEN HOTKEY", HugoUtils.stockKey);
        stock.category("SETTINGS");
        stock.action("BÖRSE ÖFFNEN", () -> Ui.open(new StockScreen(mc().gui.screen())));
        ahKeywords = stock.text("AH TITEL-WÖRTER", "auktion,auction,ah");
        orderKeywords = stock.text("ORDER TITEL-WÖRTER", "order,orders,auftrag,aufträge");
        stock.category("COLORS");
        upColor = stock.color("UP COLOR", Ui.GREEN);
        downColor = stock.color("DOWN COLOR", Ui.RED);
        chartColor = stock.color("CHART COLOR", Ui.BLUE);

        itemHud = plain("itemhud", "CUSTOM ITEM HUD", "Eigene Tracker für\nbeliebige Items", "totem_of_undying");
        itemHud.category("SETTINGS");
        itemHud.action("TRACKER VERWALTEN", () -> Ui.open(trackerList(mc().gui.screen())));

        receipt = hud("receipt", "QUITTUNG", "Trade-Log deiner Käufe,\nVerkäufe und Zahlungen", "writable_book", 0.7, 0.02, preview -> {
            List<Line> lines = new ArrayList<>();
            List<Store.Receipt> list = Store.receipts.list;
            for (int i = list.size() - 1; i >= 0 && lines.size() < receiptLines.intValue(); i--) {
                Store.Receipt r = list.get(i);
                lines.add(new Line(new SimpleDateFormat("HH:mm").format(new Date(r.time)) + " " + r.type + " " + r.amount + " $"));
            }
            return lines;
        });
        receipt.category("HOTKEYS");
        receipt.key("OPEN HOTKEY", HugoUtils.receiptKey);
        receipt.category("SETTINGS");
        receipt.action("QUITTUNGEN ÖFFNEN", () -> Ui.open(receiptList(mc().gui.screen())));
        receiptLines = receipt.slider("HUD ZEILEN", 4, 1, 10, 1);
        patternSell = receipt.text("MUSTER VERKAUF", PREFIX + "(?:du hast|you) (?:erfolgreich )?(?:sold )?(?<item>.+?) (?:für|for) " + AMOUNT + "(?: (?:an|to) (?<player>\\w+))?(?: verkauft)?[.!]?$");
        patternBuy = receipt.text("MUSTER KAUF", PREFIX + "(?:du hast|you bought) (?<item>.+?) (?:(?:von|from) (?<player>\\w+) )?(?:für|for) " + AMOUNT + "(?: (?:gekauft))?(?: (?:von|from) (?<player2>\\w+))?[.!]?$");
        patternPayOut = receipt.text("MUSTER ÜBERWIESEN", PREFIX + "(?:du hast (?<player>\\w+) " + AMOUNT + " (?:überwiesen|gesendet|gegeben)|you (?:paid|sent) (?<player2>\\w+) " + AMOUNT.replace("<amount>", "<amount2>") + ")[.!]?$");
        patternPayIn = receipt.text("MUSTER ERHALTEN", PREFIX + "(?<player>\\w+) (?:hat dir|paid you|sent you) " + AMOUNT + "(?: (?:überwiesen|gesendet|gegeben))?[.!]?$");

        unitPrice = plain("unitprice", "STÜCKPREIS-RECHNER", "Zeigt im AH-Tooltip\nden Preis pro Stück", "gold_ingot");
        unitPrice.category("COLORS");
        unitColor = unitPrice.color("TEXT COLOR", 0xFFFFD24A);

        antiBreak = hud("antibreak", "ANTI-BREAK WARNUNG", "Warnt bei niedriger\nHaltbarkeit", "iron_pickaxe", 0.4, 0.65, Modules::breakLines);
        antiBreak.category("SETTINGS");
        durability = antiBreak.slider("SCHWELLE %", 10, 1, 50, 1);
        breakSound = antiBreak.check("SOUND", true);
        breakCooldown = antiBreak.slider("SOUND COOLDOWN S", 15, 2, 120, 1);

        pvp = hud("pvp", "PVP COOLDOWNS", "Timer für Perlen, Äpfel\nund Trank-Effekte", "ender_pearl", 0.01, 0.6, Modules::pvpLines);
        pvp.category("SETTINGS");
        gappleSeconds = pvp.slider("GAPPLE TIMER S", 0, 0, 120, 1);

        shopping = hud("shopping", "EINKAUFSLISTE", "Rohstoffe für dein\nBauprojekt abhaken", "crafting_table", 0.01, 0.2, Modules::shoppingHud);
        shopping.category("HOTKEYS");
        shopping.key("OPEN HOTKEY", HugoUtils.shoppingKey);
        shopping.category("SETTINGS");
        shopping.action("ZIELE FESTLEGEN", () -> Ui.open(shoppingList(mc().gui.screen())));
        shoppingLines = shopping.slider("HUD ZEILEN", 8, 2, 20, 1);

        shulker = plain("shulker", "SHULKER-ÜBERSICHT", "Summiert gleiche Items\nim Shulker-Tooltip", "shulker_box");
        shulker.category("COLORS");
        shulkerColor = shulker.color("TEXT COLOR", 0xFF77BBFF);

        farm = hud("farm", "FARM-EFFIZIENZ", "Items pro Minute\nund pro Stunde", "wheat", 0.75, 0.35, Modules::farmLines);
        farm.category("HOTKEYS");
        farm.key("START/STOP HOTKEY", HugoUtils.farmToggleKey);
        farm.key("RESET HOTKEY", HugoUtils.farmResetKey);
        farm.category("SETTINGS");
        farm.action("START / PAUSE", Modules::farmToggle);
        farm.action("RESET", Modules::farmReset);

        chestIndex = plain("chests", "KISTEN-INDEX", "Merkt sich Inhalte\ngeöffneter Kisten", "chest");
        chestIndex.category("HOTKEYS");
        chestIndex.key("OPEN HOTKEY", HugoUtils.chestKey);
        chestIndex.category("SETTINGS");
        chestIndex.action("SUCHE ÖFFNEN", () -> Ui.open(chestList(mc().gui.screen())));

        clickProtect = plain("clickprotect", "KLICK-SCHUTZ", "Doppelklick bei\nteuren Käufen", "barrier");
        clickProtect.category("SETTINGS");
        priceLimit = clickProtect.text("PREIS-LIMIT $", "10000");

        shield = hud("shield", "SHIELD STATUS", "Schild aktiv oder\ndurch Axt deaktiviert", "shield", 0.45, 0.72, Modules::shieldLines);

        confirmDisconnect = plain("disconnect", "CONFIRM DISCONNECT", "Zweiter Klick vor\ndem Trennen", "oak_door");

        smartChat = plain("smartchat", "SMART CHAT", "Chat-Tabs: ALL, TRADE,\nCLAN, MSG", "oak_sign");
        smartChat.category("SETTINGS");
        chatTrade = smartChat.text("TRADE/AH FILTER", "(?i)(\\[ah\\]|auktion|auction|order|verkauf|gekauft|trade|\\$)");
        chatClan = smartChat.text("CLAN FILTER", "(?i)(^\\W*\\[?clan\\]?)");
        chatMsg = smartChat.text("MSG FILTER", "(?i)(->|→|flüstert|whispers|\\bmsg\\b)");
        smartChat.category("COLORS");
        chatActive = smartChat.color("ACCENT COLOR", Ui.ACTIVE);
        chatIdle = smartChat.color("BACKGROUND COLOR", 0xCC1E1E1E);
        chatText = smartChat.color("TEXT COLOR", Ui.WHITE);

        invHelper = plain("inventory", "INVENTORY HELPER", "Inventar-Suche und\nSlot-Lock gegen Droppen", "compass");
        invHelper.category("HOTKEYS");
        invHelper.key("SLOT LOCK HOTKEY", HugoUtils.lockKey);
        invHelper.category("SETTINGS");
        searchBar = invHelper.check("SUCHLEISTE", true);
        invHelper.category("COLORS");
        highlightColor = invHelper.color("HIGHLIGHT COLOR", 0x8855FF55);
        lockColor = invHelper.color("LOCK COLOR", 0x66FF4444);

        priceAlert = plain("pricealert", "PRICE ALERT", "Alarm bei Angeboten\nunter Wunschpreis", "bell");
        priceAlert.category("SETTINGS");
        priceAlert.action("WUNSCHPREISE", () -> Ui.open(alertList(mc().gui.screen())));
        priceAlert.category("COLORS");
        alertBg = priceAlert.color("BACKGROUND COLOR", 0xF02E3B55);
        alertText = priceAlert.color("TEXT COLOR", Ui.WHITE);

        coords = hud("coords", "COORDS & CHUNK", "Position, Richtung,\nBiom, Slime-Chunk", "map", 0.01, 0.02, Modules::coordLines);
        coords.category("SETTINGS");
        slimeSeed = coords.text("WELT-SEED (SLIME)", "");

        quickActions = plain("quick", "QUICK ACTIONS", "Schnellwahl für\nServer-Menüs", "nether_star");
        quickActions.category("HOTKEYS");
        quickActions.key("OPEN HOTKEY", HugoUtils.quickKey);
        quickActions.category("SETTINGS");
        quickActions.action("MENÜ ÖFFNEN", () -> Ui.open(new QuickScreen(mc().gui.screen())));
        quickActions.action("BUTTONS BEARBEITEN", () -> Ui.open(quickEditor(mc().gui.screen())));
        quickActions.category("COLORS");
        quickTile = quickActions.color("ACCENT COLOR", Ui.ACTIVE);
        quickBorder = quickActions.color("COLOR", Ui.ACTIVE_BORDER);

        for (Module m : ALL) m.load(Store.config.modules.get(m.id));
    }

    // ---------------------------------------------------------------- Inventar

    private static List<ItemStack> contents(ItemStack stack) {
        ItemContainerContents c = stack.get(DataComponents.CONTAINER);
        return c == null ? List.of() : c.nonEmptyItemCopyStream().toList();
    }

    public static Map<String, Integer> inventory(boolean shulkers) {
        Map<String, Integer> out = new HashMap<>();
        if (mc().player == null) return out;
        Inventory inv = mc().player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            out.merge(Ui.id(s.getItem()), s.getCount(), Integer::sum);
            if (shulkers) for (ItemStack in : contents(s)) out.merge(Ui.id(in.getItem()), in.getCount() * s.getCount(), Integer::sum);
        }
        return out;
    }

    public static List<String> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) return List.of();
        List<String> out = new ArrayList<>();
        for (Component line : lore.lines()) out.add(line.getString());
        return out;
    }

    // ---------------------------------------------------------------- HUD-Inhalte

    private static List<Line> breakLines(boolean preview) {
        List<Line> lines = new ArrayList<>();
        if (mc().player == null) return lines;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = mc().player.getItemBySlot(slot);
            if (s.isEmpty() || !s.isDamageableItem()) continue;
            int left = s.getMaxDamage() - s.getDamageValue();
            double percent = left * 100.0 / s.getMaxDamage();
            if (percent <= durability.num || preview) {
                lines.add(new Line(s, s.getHoverName().getString() + ": " + left, preview ? 0 : Ui.RED, (float) (percent / 100)));
            }
        }
        return lines;
    }

    private static List<Line> pvpLines(boolean preview) {
        List<Line> lines = new ArrayList<>();
        if (mc().player == null) return lines;
        for (String id : new String[]{"minecraft:ender_pearl", "minecraft:golden_apple", "minecraft:enchanted_golden_apple"}) {
            float[] c = cooldowns.get(id);
            if (c != null && c[0] > 0) lines.add(new Line(Ui.stack(id), seconds(c), 0, c[0]));
        }
        long left = gappleUntil - System.currentTimeMillis();
        if (left > 0) {
            lines.add(new Line(Ui.stack("minecraft:golden_apple"), (left / 1000 + 1) + "s", 0,
                    (float) (left / Math.max(1.0, gappleSeconds.num * 1000))));
        }
        for (MobEffectInstance e : mc().player.getActiveEffects()) {
            String key = e.getEffect().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
            String name = switch (key) {
                case "strength" -> "Stärke";
                case "speed" -> "Schnelligkeit";
                case "fire_resistance" -> "Feuerresistenz";
                default -> null;
            };
            if (name == null) continue;
            int ticks = e.getDuration();
            String time = ticks < 0 ? "∞" : ticks / 1200 + ":" + String.format("%02d", ticks / 20 % 60);
            lines.add(new Line(null, name + " " + (e.getAmplifier() + 1) + "  " + time, 0, ticks < 0 ? 1f : Math.min(1f, ticks / 3600f)));
        }
        if (preview && lines.isEmpty()) lines.add(new Line(null, "Stärke 2  1:30", 0, 0.5f));
        return lines;
    }

    /** Restzeit wird aus der beobachteten Abnahme pro Tick geschätzt. */
    private static String seconds(float[] c) {
        return c[1] > 0 ? String.format(Locale.GERMANY, "%.1fs", c[0] / c[1] / 20f) : "...";
    }

    private static List<Line> shieldLines(boolean preview) {
        float[] c = cooldowns.get("minecraft:shield");
        if (c != null && c[0] > 0) return List.of(new Line(Ui.stack("minecraft:shield"), "DEAKTIVIERT " + seconds(c), Ui.RED, c[0]));
        if (mc().player != null && mc().player.isBlocking()) {
            return List.of(new Line(Ui.stack("minecraft:shield"), "AKTIV", Ui.GREEN, -1f));
        }
        boolean holding = mc().player != null && (Ui.id(mc().player.getOffhandItem().getItem()).equals("minecraft:shield")
                || Ui.id(mc().player.getMainHandItem().getItem()).equals("minecraft:shield"));
        return holding || preview ? List.of(new Line(Ui.stack("minecraft:shield"), "BEREIT", 0, -1f)) : List.of();
    }

    private static List<Line> shoppingHud(boolean preview) {
        List<Line> lines = new ArrayList<>();
        if (mc().player == null || Store.config.targets.isEmpty()) return lines;
        Map<String, Integer> inv = inventory(true);
        Map<String, Integer> targets = new LinkedHashMap<>();
        for (Store.Target t : Store.config.targets) {
            targets.merge(t.item, t.amount, Integer::sum);
            int have = inv.getOrDefault(t.item, 0);
            lines.add(new Line((have >= t.amount ? "✔ " : "• ") + Ui.name(t.item) + " " + have + "/" + t.amount,
                    have >= t.amount ? Ui.GREEN : 0));
        }
        for (Map.Entry<String, Integer> e : Recipes.resolve(targets, inv).entrySet()) {
            if (targets.containsKey(e.getKey())) continue;
            int have = 0;
            for (String option : Recipes.options(e.getKey())) have += inv.getOrDefault(option, 0);
            lines.add(new Line("  " + (have >= e.getValue() ? "✔ " : "- ") + Ui.name(e.getKey()) + " " + have + "/" + e.getValue(),
                    have >= e.getValue() ? Ui.GREEN : 0));
            if (lines.size() >= shoppingLines.intValue()) break;
        }
        return lines;
    }

    private static List<Line> farmLines(boolean preview) {
        long ms = farmElapsed + (farmRunning ? System.currentTimeMillis() - farmStarted : 0);
        List<Line> lines = new ArrayList<>();
        if (ms == 0 && !farmRunning && !preview) return lines;
        lines.add(new Line((farmRunning ? "● " : "❚❚ ") + String.format("%02d:%02d", ms / 60000, ms / 1000 % 60)));
        double minutes = Math.max(ms / 60000.0, 1.0 / 60);
        farmGained.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(4).forEach(e -> {
            double perMin = e.getValue() / minutes;
            lines.add(new Line(Ui.stack(e.getKey()), PriceParser.format(Math.round(perMin)) + "/min  "
                    + PriceParser.format(Math.round(perMin * 60)) + "/h", 0, -1f));
        });
        return lines;
    }

    public static void farmToggle() {
        if (!farm.enabled) {
            showBanner("Farm-Effizienz zuerst im Menü aktivieren");
            return;
        }
        long now = System.currentTimeMillis();
        if (farmRunning) farmElapsed += now - farmStarted;
        else farmStarted = now;
        farmRunning = !farmRunning;
        lastInventory = null;
    }

    public static void farmReset() {
        farmElapsed = 0;
        farmStarted = System.currentTimeMillis();
        farmGained.clear();
        lastInventory = null;
    }

    private static List<Line> coordLines(boolean preview) {
        if (mc().player == null || mc().level == null) return List.of();
        BlockPos pos = mc().player.blockPosition();
        float yaw = ((mc().player.getYRot() % 360) + 360) % 360;
        String dir = new String[]{"S", "W", "N", "E"}[Math.round(yaw / 90f) % 4];
        String biome = mc().level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
        List<Line> lines = new ArrayList<>();
        lines.add(new Line("X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ()));
        lines.add(new Line("Richtung: " + dir));
        lines.add(new Line("Biom: " + biome));
        String seed = slimeSeed.text.trim();
        if (!mc().level.dimension().identifier().getPath().equals("overworld")) {
            lines.add(new Line("Slime-Chunk: -"));
        } else if (seed.isEmpty()) {
            lines.add(new Line("Slime-Chunk: Seed fehlt"));
        } else {
            long value;
            try {
                value = Long.parseLong(seed);
            } catch (NumberFormatException e) {
                value = seed.hashCode();
            }
            boolean slime = slimeChunk(value, pos.getX() >> 4, pos.getZ() >> 4);
            lines.add(new Line("Slime-Chunk: " + (slime ? "JA" : "NEIN"), slime ? Ui.GREEN : 0));
        }
        return lines;
    }

    static boolean slimeChunk(long seed, int x, int z) {
        long mixed = seed + (x * x * 4987142) + (x * 5947611) + (z * z * 4392871L) + (z * 389711) ^ 987234911L;
        return new Random(mixed).nextInt(10) == 0;
    }

    // ---------------------------------------------------------------- Ticks & Rendering

    public static void startTick(Minecraft mc) {
        // Gesperrter Hotbar-Slot: Drop-Tastendrücke verwerfen, bevor das Spiel sie verarbeitet.
        if (mc.player != null && mc.gui.screen() == null && invHelper.enabled
                && Store.config.lockedSlots.contains(mc.player.getInventory().getSelectedSlot())) {
            while (mc.options.keyDrop.consumeClick()) {
                showBanner("Slot ist gesperrt");
            }
        }
    }

    public static void endTick(Minecraft mc) {
        if (mc.player == null) {
            lastInventory = null;
            cooldowns.clear();
            return;
        }
        for (String id : new String[]{"minecraft:ender_pearl", "minecraft:golden_apple", "minecraft:enchanted_golden_apple", "minecraft:shield"}) {
            float now = mc.player.getCooldowns().getCooldownPercent(Ui.stack(id), 0f);
            float[] c = cooldowns.computeIfAbsent(id, k -> new float[2]);
            if (c[0] > now && now > 0) c[1] = c[0] - now;
            else if (now > c[0]) c[1] = 0;
            c[0] = now;
        }

        boolean eating = mc.player.isUsingItem() && Ui.id(mc.player.getUseItem().getItem()).endsWith("golden_apple");
        if (eating && !wasEating) eatCount = countGapples();
        if (!eating && wasEating && countGapples() < eatCount && gappleSeconds.num > 0) {
            gappleUntil = System.currentTimeMillis() + (long) (gappleSeconds.num * 1000);
        }
        wasEating = eating;

        if (farmRunning && farm.enabled) {
            // Offene Menüs zählen nicht, sonst würden Kisten-Transfers als Ertrag gelten.
            if (mc.gui.screen() == null) {
                Map<String, Integer> now = inventory(false);
                if (lastInventory != null) {
                    now.forEach((id, n) -> {
                        int gain = n - lastInventory.getOrDefault(id, 0);
                        if (gain > 0) farmGained.merge(id, gain, Integer::sum);
                    });
                }
                lastInventory = now;
            } else {
                lastInventory = null;
            }
        }

        if (antiBreak.enabled && breakSound.on() && !breakLines(false).isEmpty()
                && System.currentTimeMillis() - lastBreakSound > breakCooldown.num * 1000) {
            lastBreakSound = System.currentTimeMillis();
            Ui.ping();
        }
    }

    private static int countGapples() {
        Map<String, Integer> inv = inventory(false);
        return inv.getOrDefault("minecraft:golden_apple", 0) + inv.getOrDefault("minecraft:enchanted_golden_apple", 0);
    }

    public static void renderHud(GuiGraphicsExtractor g) {
        Minecraft mc = mc();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() instanceof HudEditorScreen) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        for (HudModule m : HUDS) if (m.enabled) m.render(g, w, h, false);
        renderTrackers(g, w, h);
        renderBanner(g, w);
    }

    public static void renderTrackers(GuiGraphicsExtractor g, int w, int h) {
        if (!itemHud.enabled || mc().player == null) return;
        Map<String, Integer> plain = inventory(false), deep = inventory(true);
        for (Store.Tracker t : Store.config.trackers) {
            int x = (int) (t.x * w), y = (int) (t.y * h);
            String count = String.valueOf((t.shulkers ? deep : plain).getOrDefault(t.item, 0));
            int width = 28 + Ui.width(count);
            Ui.box(g, x, y, width, 22, t.bgColor, t.borderColor);
            Ui.item(g, Ui.stack(t.item), x + 3, y + 3);
            Ui.text(g, count, x + 23, y + 7, t.textColor);
        }
    }

    public static void showBanner(String text) {
        banner = text;
        bannerUntil = System.currentTimeMillis() + 5000;
    }

    public static void renderBanner(GuiGraphicsExtractor g, int width) {
        if (System.currentTimeMillis() > bannerUntil) return;
        int w = Ui.width(banner) + 24;
        Ui.box(g, (width - w) / 2, 8, w, 22, alertBg.color(), Ui.ACTIVE_BORDER);
        Ui.centered(g, banner, width / 2, 15, alertText.color());
    }

    // ---------------------------------------------------------------- Tooltip, Chat, Markt

    public static void tooltip(ItemStack stack, List<Component> lines) {
        if (unitPrice.enabled && stack.getCount() > 1) {
            List<String> text = new ArrayList<>();
            for (Component c : lines) text.add(c.getString());
            PriceParser.Price p = PriceParser.find(text);
            if (p != null && !p.perUnit()) {
                lines.add(Component.literal("Stückpreis: " + PriceParser.format(p.unit(stack.getCount())) + " $")
                        .withStyle(s -> s.withColor(unitColor.color() & 0xFFFFFF)));
            }
        }
        if (shulker.enabled) {
            Map<String, Integer> sum = new HashMap<>();
            for (ItemStack in : contents(stack)) sum.merge(Ui.id(in.getItem()), in.getCount(), Integer::sum);
            if (!sum.isEmpty() && Ui.id(stack.getItem()).endsWith("shulker_box")) {
                lines.add(Component.literal("Zusammenfassung:").withStyle(ChatFormatting.GRAY));
                sum.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> lines.add(Component
                        .literal(String.format(Locale.GERMANY, "%,dx ", e.getValue()) + Ui.name(e.getKey()))
                        .withStyle(s -> s.withColor(shulkerColor.color() & 0xFFFFFF))));
            }
        }
    }

    public static void message(String raw) {
        if (!receipt.enabled) return;
        String text = PriceParser.clean(raw);
        Setting[] patterns = {patternPayOut, patternPayIn, patternSell, patternBuy};
        String[] types = {"ZAHLUNG", "ERHALTEN", "VERKAUF", "KAUF"};
        for (int i = 0; i < patterns.length; i++) {
            Matcher m;
            try {
                m = Pattern.compile(patterns[i].text).matcher(text);
            } catch (RuntimeException e) {
                continue;
            }
            // "du hast ... gekauft" darf nicht als Verkauf zählen.
            if (!m.find() || (types[i].equals("VERKAUF") && text.toLowerCase(Locale.ROOT).contains("gekauft"))) continue;
            if (types[i].equals("KAUF") && text.toLowerCase(Locale.ROOT).contains("verkauft")) continue;
            Store.Receipt r = new Store.Receipt();
            r.time = System.currentTimeMillis();
            r.type = types[i];
            r.amount = first(group(m, "amount"), group(m, "amount2"));
            r.player = first(group(m, "player"), group(m, "player2"));
            r.item = group(m, "item");
            r.raw = text;
            Store.receipts.list.add(r);
            if (Store.receipts.list.size() > 2000) Store.receipts.list.remove(0);
            Store.dirty("receipts");
            return;
        }
    }

    private static String group(Matcher m, String name) {
        try {
            String v = m.group(name);
            return v == null ? "" : v;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static String first(String a, String b) {
        return a.isEmpty() ? b : a;
    }

    private static boolean titleMatches(String title, String keywords) {
        for (String k : keywords.split(",")) {
            if (k.isBlank()) continue;
            if (Pattern.compile("(?iu)(?<![\\p{L}])" + Pattern.quote(k.trim()) + "(?![\\p{L}])").matcher(title).find()) return true;
        }
        return false;
    }

    public static boolean isMarket(String title) {
        return titleMatches(title, ahKeywords.text) || titleMatches(title, orderKeywords.text);
    }

    /** Liest Preise aus einem sichtbaren AH-/Order-Menü. */
    public static void scanMarket(String title, List<ItemStack> stacks) {
        if (!stock.enabled && !priceAlert.enabled) return;
        boolean order = titleMatches(title, orderKeywords.text);
        if (!order && !titleMatches(title, ahKeywords.text)) return;
        long now = System.currentTimeMillis();
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            PriceParser.Price price = PriceParser.find(lore(s));
            if (price == null) continue;
            double unit = price.unit(s.getCount());
            String id = Ui.id(s.getItem());
            if (stock.enabled) {
                List<Store.Point> history = Store.market.items.computeIfAbsent(id, k -> new ArrayList<>());
                boolean known = false;
                for (int i = history.size() - 1; i >= 0 && now - history.get(i).t < 300_000; i--) {
                    Store.Point p = history.get(i);
                    if (p.order == order && Math.abs(p.p - unit) < 0.005) {
                        known = true;
                        break;
                    }
                }
                if (!known) {
                    history.add(new Store.Point(now, unit, order));
                    if (history.size() > 500) history.remove(0);
                    Store.dirty("market");
                }
            }
            if (!priceAlert.enabled) continue;
            for (Store.Alert a : Store.config.alerts) {
                String mark = id + "@" + unit;
                if (!a.item.equals(id) || unit > a.price || now - alerted.getOrDefault(mark, 0L) < 300_000) continue;
                alerted.put(mark, now);
                showBanner("PRICE ALERT: " + Ui.name(id) + " für " + PriceParser.format(unit) + " $");
                Ui.ping();
            }
        }
    }

    // ---------------------------------------------------------------- Listen-Fenster

    private static ListScreen.Action remove(List<?> list, Object value) {
        return new ListScreen.Action("X", () -> {
            list.remove(value);
            Store.dirty("config");
        });
    }

    private static boolean matches(String query, String... values) {
        for (String v : values) if (v != null && v.toLowerCase(Locale.ROOT).contains(query)) return true;
        return false;
    }

    public static ListScreen receiptList(Screen parent) {
        return new ListScreen("QUITTUNGEN", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            SimpleDateFormat f = new SimpleDateFormat("dd.MM. HH:mm");
            for (int i = Store.receipts.list.size() - 1; i >= 0; i--) {
                Store.Receipt r = Store.receipts.list.get(i);
                if (!matches(q, r.type, r.player, r.item, r.raw)) continue;
                rows.add(new ListScreen.Row(null, f.format(new Date(r.time)) + "  " + r.type + "  " + r.amount + " $",
                        (r.player.isEmpty() ? "" : r.player + "  ") + (r.item.isEmpty() ? r.raw : r.item), List.of(), null));
            }
            return rows;
        }, List.of());
    }

    public static ListScreen chestList(Screen parent) {
        return new ListScreen("KISTEN-INDEX", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            String server = ScreenHooks.serverId();
            for (Map.Entry<String, Store.Chest> entry : Store.chests.map.entrySet()) {
                Store.Chest c = entry.getValue();
                if (!c.server.equals(server)) continue;
                for (Map.Entry<String, Integer> item : c.items.entrySet()) {
                    String name = Ui.name(item.getKey());
                    if (!matches(q, name, item.getKey())) continue;
                    rows.add(new ListScreen.Row(Ui.stack(item.getKey()), item.getValue() + "x " + name,
                            "X " + c.x + "  Y " + c.y + "  Z " + c.z + "  (" + c.dimension + ")",
                            List.of(new ListScreen.Action("X", () -> {
                                Store.chests.map.remove(entry.getKey());
                                Store.dirty("chests");
                            })), null));
                    if (rows.size() >= 200) return rows;
                }
            }
            return rows;
        }, List.of());
    }

    public static ListScreen shoppingList(Screen parent) {
        ListScreen[] self = new ListScreen[1];
        self[0] = new ListScreen("EINKAUFSLISTE", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            for (Store.Target t : Store.config.targets) {
                if (!matches(q, Ui.name(t.item), t.item)) continue;
                rows.add(new ListScreen.Row(Ui.stack(t.item), Ui.name(t.item), "Ziel: " + t.amount, List.of(
                        new ListScreen.Action("MENGE", () -> Ui.open(new InputScreen("MENGE", String.valueOf(t.amount), v -> {
                            t.amount = (int) Math.max(1, Math.min(1_000_000, PriceParser.parse(v.trim(), null)));
                            Store.dirty("config");
                        }, self[0]))),
                        remove(Store.config.targets, t)), null));
            }
            return rows;
        }, List.of(new ListScreen.Action("+ ITEM", () -> Ui.open(ItemPickerScreen.create(self[0], id -> {
            Store.config.targets.add(new Store.Target(id, 1));
            Store.dirty("config");
        })))));
        return self[0];
    }

    private static ListScreen.Action swatch(Screen parent, String label, int color, java.util.function.IntConsumer set) {
        return new ListScreen.Action("", color == 0 ? 0x01000000 : color,
                () -> Ui.open(new ColorScreen(label, color, color, c -> {
                    set.accept(c);
                    Store.dirty("config");
                }, parent)));
    }

    public static ListScreen trackerList(Screen parent) {
        ListScreen[] self = new ListScreen[1];
        self[0] = new ListScreen("ITEM TRACKER", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            for (Store.Tracker t : Store.config.trackers) {
                if (!matches(q, Ui.name(t.item), t.item)) continue;
                rows.add(new ListScreen.Row(Ui.stack(t.item), Ui.name(t.item), "Farben: Text, Hintergrund, Rahmen", List.of(
                        new ListScreen.Action(t.shulkers ? "SHULKER ✔" : "SHULKER ✘", () -> {
                            t.shulkers = !t.shulkers;
                            Store.dirty("config");
                        }),
                        swatch(self[0], "TEXT COLOR", t.textColor, c -> t.textColor = c),
                        swatch(self[0], "BACKGROUND COLOR", t.bgColor, c -> t.bgColor = c),
                        swatch(self[0], "COLOR", t.borderColor, c -> t.borderColor = c),
                        remove(Store.config.trackers, t)), null));
            }
            return rows;
        }, List.of(new ListScreen.Action("+ ITEM", () -> Ui.open(ItemPickerScreen.create(self[0], id -> {
            Store.Tracker t = new Store.Tracker();
            t.item = id;
            t.y = 0.3 + (Store.config.trackers.size() % 8) * 0.08;
            Store.config.trackers.add(t);
            itemHud.enabled = true;
            itemHud.save();
        })))));
        return self[0];
    }

    public static ListScreen alertList(Screen parent) {
        ListScreen[] self = new ListScreen[1];
        self[0] = new ListScreen("WUNSCHPREISE", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            for (Store.Alert a : Store.config.alerts) {
                if (!matches(q, Ui.name(a.item), a.item)) continue;
                rows.add(new ListScreen.Row(Ui.stack(a.item), Ui.name(a.item), "Maximal " + PriceParser.format(a.price) + " $ pro Stück",
                        List.of(new ListScreen.Action("PREIS", () -> Ui.open(priceInput(a, self[0]))),
                                remove(Store.config.alerts, a)), null));
            }
            return rows;
        }, List.of(new ListScreen.Action("+ ITEM", () -> Ui.open(ItemPickerScreen.create(self[0], id -> {
            Store.Alert a = new Store.Alert(id, 0);
            Store.config.alerts.add(a);
            Ui.open(priceInput(a, self[0]));
        })))));
        return self[0];
    }

    private static InputScreen priceInput(Store.Alert a, Screen parent) {
        return new InputScreen("PREIS PRO STÜCK (z.B. 1,5k)", PriceParser.format(a.price), v -> {
            PriceParser.Price p = PriceParser.find(List.of("preis " + v));
            if (p != null) a.price = p.value();
            Store.dirty("config");
        }, parent);
    }

    public static ListScreen quickEditor(Screen parent) {
        ListScreen[] self = new ListScreen[1];
        self[0] = new ListScreen("BUTTONS BEARBEITEN", parent, q -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            for (Store.Quick b : Store.config.quick) {
                if (!matches(q, b.label, b.command)) continue;
                rows.add(new ListScreen.Row(null, b.label, "/" + b.command, List.of(
                        new ListScreen.Action("NAME", () -> Ui.open(new InputScreen("NAME", b.label, v -> {
                            b.label = v;
                            Store.dirty("config");
                        }, self[0]))),
                        new ListScreen.Action("BEFEHL", () -> Ui.open(new InputScreen("SERVER-BEFEHL (ohne /)", b.command, v -> {
                            b.command = v.startsWith("/") ? v.substring(1) : v;
                            Store.dirty("config");
                        }, self[0]))),
                        remove(Store.config.quick, b)), null));
            }
            return rows;
        }, List.of(new ListScreen.Action("+ BUTTON", () -> {
            Store.config.quick.add(new Store.Quick("Neu", "spawn"));
            Store.dirty("config");
        })));
        return self[0];
    }
}
