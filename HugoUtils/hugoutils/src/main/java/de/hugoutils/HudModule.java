package de.hugoutils;

import de.hugoutils.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Modul mit verschiebbarem HUD-Element im einheitlichen Stil. */
public class HudModule extends Module {
    public record Line(ItemStack icon, String text, int color, float bar) {
        public Line(String text) { this(null, text, 0, -1f); }
        public Line(String text, int color) { this(null, text, color, -1f); }
    }

    public interface Content {
        List<Line> lines(boolean preview);
    }

    public final Setting scale, corners, width, background, color, accent, backgroundColor, textColor;
    private final Content content;
    private final double defX, defY;
    public int lastX, lastY, lastW, lastH;

    public HudModule(String id, String title, String description, String icon, double x, double y, Content content) {
        super(id, title, description, icon);
        this.content = content;
        this.defX = x;
        this.defY = y;
        category("DISPLAY");
        scale = slider("HUD SCALE", 1.0, 0.5, 2.5, 0.05);
        corners = slider("CORNERS", 3, 0, 8, 1);
        width = slider("WIDTH", 110, 60, 260, 1);
        background = choice("BACKGROUND", 2, "VANILLA", "TRANSPARENT", "ROUNDED");
        category("COLORS");
        color = color("COLOR", 0xFF5577CC);
        accent = color("ACCENT COLOR", 0xFF4A77E5);
        backgroundColor = color("BACKGROUND COLOR", 0xCC1E1E1E);
        textColor = color("TEXT COLOR", 0xFFFFFFFF);
    }

    public double[] position() {
        return Store.config.hud.computeIfAbsent(id, k -> new double[]{defX, defY});
    }

    public void render(GuiGraphicsExtractor g, int screenW, int screenH, boolean preview) {
        List<Line> lines = content.lines(preview);
        if (lines.isEmpty()) {
            if (!preview) return;
            lines = List.of(new Line("(leer)"));
        }
        float s = (float) scale.num;
        int w = width.intValue();
        for (Line l : lines) w = Math.max(w, Ui.width(l.text()) + (l.icon() != null ? 30 : 10));
        int h = 16;
        for (Line l : lines) h += rowHeight(l);
        double[] pos = position();
        int x = (int) Math.max(0, Math.min(pos[0] * screenW, screenW - w * s));
        int y = (int) Math.max(0, Math.min(pos[1] * screenH, screenH - h * s));
        lastX = x;
        lastY = y;
        lastW = (int) (w * s);
        lastH = (int) (h * s);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        int mode = background.intValue();
        if (mode == 0) {
            g.fill(0, 0, w, h, 0x80000000);
        } else if (mode == 2) {
            Ui.round(g, 0, 0, w, h, corners.intValue(), color.color());
            Ui.round(g, 1, 1, w - 2, h - 2, Math.max(0, corners.intValue() - 1), backgroundColor.color());
        }
        Ui.text(g, title, 5, 4, accent.color());
        int row = 15;
        for (Line l : lines) {
            int tx = 5;
            if (l.icon() != null) {
                Ui.item(g, l.icon(), 4, row - 1);
                tx = 24;
            }
            Ui.text(g, l.text(), tx, row + (l.icon() != null ? 3 : 0), l.color() != 0 ? l.color() : textColor.color());
            if (l.bar() >= 0) {
                int by = row + rowHeight(l) - 3;
                g.fill(5, by, w - 5, by + 2, 0xFF333333);
                g.fill(5, by, 5 + (int) ((w - 10) * Math.min(1f, l.bar())), by + 2, accent.color());
            }
            row += rowHeight(l);
        }
        g.pose().popMatrix();
    }

    private static int rowHeight(Line l) {
        return (l.icon() != null ? 17 : 11) + (l.bar() >= 0 ? 4 : 0);
    }
}
