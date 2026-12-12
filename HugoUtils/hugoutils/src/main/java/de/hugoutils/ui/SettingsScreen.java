package de.hugoutils.ui;

import com.mojang.blaze3d.platform.InputConstants;
import de.hugoutils.Module;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** Detail-Einstellungen eines Moduls. */
public class SettingsScreen extends BaseScreen {
    private final Module module;
    private Module.Setting capturing, dragging;
    private int trackX, trackW;

    public SettingsScreen(Module module, Screen parent) {
        super(module.title, parent);
        this.module = module;
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Ui.text(g, Ui.fit(module.description.replace('\n', ' '), pw - 20), px + 10, py + 22, Ui.GRAY);
        g.fill(px + 8, py + 34, px + pw - 8, py + 35, Ui.BORDER);
        int top = py + 38, bottom = py + ph - 6;
        int total = 0;
        for (Module.Setting s : module.settings) total += s.type == Module.Type.CATEGORY ? 18 : 20;
        maxScroll = Math.max(0, total - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
        g.enableScissor(px, top, px + pw, bottom);
        int y = top - scroll;
        for (Module.Setting s : module.settings) {
            int h = s.type == Module.Type.CATEGORY ? 18 : 20;
            if (y >= top - 4 && y + h <= bottom + 4) row(g, s, y, mouseX, mouseY);
            y += h;
        }
        g.disableScissor();
    }

    private void row(GuiGraphicsExtractor g, Module.Setting s, int y, int mouseX, int mouseY) {
        int right = px + pw - 10;
        if (s.type == Module.Type.CATEGORY) {
            String label = "— " + s.label;
            Ui.text(g, label, px + 10, y + 6, Ui.GRAY);
            g.fill(px + 16 + Ui.width(label), y + 10, right, y + 11, Ui.BORDER);
            return;
        }
        if (s.type == Module.Type.ACTION) {
            button(g, px + 10, y + 1, pw - 20, 17, s.label, mouseX, mouseY, s.action);
            return;
        }
        int cw = Math.min(190, pw / 2);
        int cx = right - cw;
        Ui.text(g, Ui.fit(s.label, pw - cw - 24), px + 10, y + 6, Ui.WHITE);
        switch (s.type) {
            case SLIDER -> {
                Ui.box(g, cx, y + 2, 36, 15, 0xFF101010, Ui.BORDER);
                Ui.centered(g, number(s), cx + 18, y + 6, Ui.WHITE);
                area(cx, y + 2, 36, 15, (mx, my, b) -> Ui.open(new InputScreen(s.label, number(s), text -> {
                    try {
                        set(s, Double.parseDouble(text.replace(',', '.')));
                    } catch (NumberFormatException ignored) {
                        set(s, s.num);
                    }
                }, this)));
                button(g, cx + 39, y + 2, 15, 15, "X", mouseX, mouseY, () -> set(s, s.def));
                int tx = cx + 60, tw = cw - 62;
                g.fill(tx, y + 9, tx + tw, y + 10, Ui.BLUE);
                int knob = tx + (int) ((s.num - s.min) / (s.max - s.min) * tw);
                g.fill(knob - 3, y + 5, knob + 3, y + 14, Ui.BLUE);
                area(tx - 3, y + 2, tw + 6, 15, (mx, my, b) -> {
                    dragging = s;
                    trackX = tx;
                    trackW = tw;
                    drag(mx);
                });
            }
            case CHOICE -> button(g, cx, y + 1, cw, 17, "< " + s.options[s.intValue()] + " >", mouseX, mouseY,
                    () -> set(s, (s.intValue() + (mouseX < cx + cw / 2 ? s.options.length - 1 : 1)) % s.options.length));
            case CHECK -> {
                Ui.box(g, right - 14, y + 3, 14, 14, Ui.TILE, Ui.BLUE);
                if (s.on()) Ui.text(g, "✔", right - 11, y + 6, Ui.BLUE);
                area(right - 14, y + 3, 14, 14, (mx, my, b) -> set(s, s.on() ? 0 : 1));
            }
            case COLOR -> {
                Ui.box(g, right - 14, y + 3, 14, 14, s.color(), Ui.GRAY);
                area(right - 14, y + 3, 14, 14, (mx, my, b) -> Ui.open(new ColorScreen(s.label, s.color(), (int) (long) s.def,
                        c -> set(s, c & 0xFFFFFFFFL), this)));
            }
            case TEXT -> button(g, cx, y + 1, cw, 17, s.text.isEmpty() ? "(leer)" : s.text, mouseX, mouseY,
                    () -> Ui.open(new InputScreen(s.label, s.text, t -> {
                        s.text = t;
                        module.save();
                    }, this)));
            case KEY -> {
                String label = capturing == s ? "> PRESS KEY <"
                        : "[ " + (s.key.isUnbound() ? "NONE" : s.key.getTranslatedKeyMessage().getString()) + " ]";
                button(g, cx, y + 1, cw, 17, label, mouseX, mouseY, () -> capturing = s);
            }
            default -> {
            }
        }
    }

    private static String number(Module.Setting s) {
        return s.step >= 1 ? String.valueOf(s.intValue()) : String.format(java.util.Locale.ROOT, "%.2f", s.num);
    }

    private void set(Module.Setting s, double value) {
        if (s.type == Module.Type.SLIDER) {
            value = Math.round(value / s.step) * s.step;
            value = Math.max(s.min, Math.min(s.max, value));
        }
        s.num = value;
        module.save();
    }

    private void drag(double mx) {
        double f = Math.max(0, Math.min(1, (mx - trackX) / trackW));
        set(dragging, dragging.min + f * (dragging.max - dragging.min));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturing == null) return super.keyPressed(event);
        KeyMapping mapping = capturing.key;
        mapping.setKey(event.key() == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN
                : InputConstants.Type.KEYSYM.getOrCreate(event.key()));
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        capturing = null;
        return true;
    }
}
