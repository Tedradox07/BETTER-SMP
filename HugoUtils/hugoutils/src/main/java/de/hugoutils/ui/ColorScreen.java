package de.hugoutils.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.IntConsumer;

/** Hex- und RGB(A)-Farbwähler. */
public class ColorScreen extends BaseScreen {
    private static final String[] NAMES = {"R", "G", "B", "A"};
    private static final int[] SHIFT = {16, 8, 0, 24};
    private final IntConsumer changed;
    private final int fallback;
    private int color, dragging = -1;
    private EditBox hex;
    private boolean syncing;

    public ColorScreen(String title, int color, int fallback, IntConsumer changed, Screen parent) {
        super(title, parent);
        this.color = color;
        this.fallback = fallback;
        this.changed = changed;
    }

    @Override
    protected void init() {
        super.init();
        hex = new EditBox(font, px + 50, py + 30, 90, 16, Component.literal("HEX"));
        hex.setMaxLength(9);
        syncHex();
        hex.setResponder(s -> {
            if (syncing) return;
            String v = s.startsWith("#") ? s.substring(1) : s;
            if ((v.length() == 6 || v.length() == 8) && v.matches("[0-9a-fA-F]+")) {
                long parsed = Long.parseLong(v, 16);
                color = v.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
                changed.accept(color);
            }
        });
        addRenderableWidget(hex);
    }

    private void syncHex() {
        syncing = true;
        hex.setValue(String.format(Locale.ROOT, "#%08X", color));
        syncing = false;
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Ui.text(g, "HEX", px + 10, py + 34, Ui.WHITE);
        Ui.box(g, px + 150, py + 28, 40, 20, color, Ui.GRAY);
        Ui.text(g, "(AARRGGBB)", px + 198, py + 34, Ui.GRAY);
        for (int i = 0; i < 4; i++) {
            int channel = i;
            int y = py + 58 + i * 20;
            int value = (color >>> SHIFT[i]) & 255;
            Ui.text(g, NAMES[i] + " " + value, px + 10, y, Ui.WHITE);
            int x = px + 50, w = pw - 70;
            g.fill(x, y + 3, x + w, y + 5, Ui.BLUE);
            int knob = x + value * w / 255;
            g.fill(knob - 3, y - 1, knob + 3, y + 9, Ui.BLUE);
            area(x - 3, y - 3, w + 6, 14, (mx, my, b) -> {
                dragging = channel;
                drag(mx);
            });
        }
        button(g, px + 10, py + 142, 90, 18, "STANDARD", mouseX, mouseY, () -> {
            color = fallback;
            changed.accept(color);
            syncHex();
        });
    }

    private void drag(double mx) {
        int value = (int) Math.max(0, Math.min(255, (mx - (px + 50)) * 255 / (pw - 70)));
        color = (color & ~(255 << SHIFT[dragging])) | (value << SHIFT[dragging]);
        changed.accept(color);
        syncHex();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging < 0) return super.mouseDragged(event, dx, dy);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = -1;
        return super.mouseReleased(event);
    }
}
