package de.hugoutils.ui;

import de.hugoutils.Module;
import de.hugoutils.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

/** Hauptmenü: zweispaltiges Kachel-Raster. */
public class MenuScreen extends BaseScreen {
    public MenuScreen(Screen parent) {
        super("HUGOUTILS", parent);
    }

    @Override
    protected void init() {
        super.init();
        pw = Math.min(460, width - 20);
        ph = height - 20;
        px = (width - pw) / 2;
        py = 10;
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<Module> modules = Modules.ALL;
        int top = py + 26, bottom = py + ph - 30;
        int tileW = (pw - 22) / 2, tileH = 36;
        maxScroll = Math.max(0, (modules.size() + 1) / 2 * (tileH + 4) - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
        g.enableScissor(px, top, px + pw, bottom);
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            int x = px + 8 + (i % 2) * (tileW + 6);
            int y = top + (i / 2) * (tileH + 4) - scroll;
            if (y + tileH < top || y > bottom) continue;
            Ui.box(g, x, y, tileW, tileH, m.enabled ? Ui.ACTIVE : Ui.TILE, m.enabled ? Ui.ACTIVE_BORDER : Ui.BORDER);
            Ui.item(g, Ui.stack(m.icon), x + 6, y + 10);
            Ui.text(g, Ui.fit(m.title, tileW - 44), x + 28, y + 4, Ui.WHITE);
            String[] desc = m.description.split("\n", 2);
            for (int l = 0; l < desc.length; l++) Ui.text(g, Ui.fit(desc[l], tileW - 44), x + 28, y + 15 + l * 10, Ui.GRAY);
            Ui.text(g, "...", x + tileW - 14, y + 13, Ui.GRAY);
            int cy = Math.max(y, top), ch = Math.min(y + tileH, bottom) - cy;
            if (ch <= 0) continue;
            area(x, cy, tileW, ch, (mx, my, button) -> {
                if (button == 1 || mx >= x + tileW - 20) {
                    Ui.open(new SettingsScreen(m, this));
                } else {
                    m.enabled = !m.enabled;
                    m.save();
                }
            });
        }
        g.disableScissor();
        button(g, px + pw / 2 - 60, py + ph - 24, 120, 18, "HUD EDITOR", mouseX, mouseY, () -> Ui.open(new HudEditorScreen(this)));
    }
}
