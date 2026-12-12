package de.hugoutils.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Zeichen- und Item-Helfer im dunklen NoRisk-Stil. */
public final class Ui {
    public static final int PANEL = 0xF0141414, TILE = 0xFF1E1E1E, BORDER = 0xFF333333, ACTIVE = 0xFF2E3B55,
            ACTIVE_BORDER = 0xFF5577CC, BLUE = 0xFF4A77E5, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA,
            GREEN = 0xFF55DD55, RED = 0xFFEE5555;

    private Ui() {}

    public static int width(String s) {
        return Minecraft.getInstance().font.width(s);
    }

    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(Minecraft.getInstance().font, s, x, y, color, true);
    }

    public static void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        text(g, s, cx - width(s) / 2, y, color);
    }

    /** Kürzt Text auf die Breite. */
    public static String fit(String s, int max) {
        if (width(s) <= max) return s;
        while (!s.isEmpty() && width(s + "..") > max) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int inset = r - (int) Math.round(Math.sqrt(r * r - (r - i - 0.5) * (r - i - 0.5)));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    public static Item itemById(String id) {
        Identifier key = Identifier.tryParse(id);
        return BuiltInRegistries.ITEM.getValue(key != null ? key : Identifier.parse("minecraft:air"));
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    /** Item-Stacks existieren erst, wenn eine Welt geladen ist. */
    public static ItemStack stack(String id) {
        return Minecraft.getInstance().level == null ? ItemStack.EMPTY : new ItemStack(itemById(id));
    }

    public static String name(String id) {
        if (id.startsWith("#")) return "Beliebig: " + id.substring(id.indexOf(':') + 1);
        ItemStack s = stack(id);
        return s.isEmpty() ? id.substring(id.indexOf(':') + 1) : s.getHoverName().getString();
    }

    public static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (stack != null && !stack.isEmpty()) g.item(stack, x, y);
    }

    public static void ping() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f));
    }

    public static void open(net.minecraft.client.gui.screens.Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
