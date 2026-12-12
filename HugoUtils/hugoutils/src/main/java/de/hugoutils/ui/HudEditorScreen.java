package de.hugoutils.ui;

import de.hugoutils.HudModule;
import de.hugoutils.Modules;
import de.hugoutils.Store;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/** HUD-Elemente per Drag-and-Drop verschieben. */
public class HudEditorScreen extends BaseScreen {
    private HudModule module;
    private Store.Tracker tracker;
    private double offX, offY;

    public HudEditorScreen(Screen parent) {
        super("HUD EDITOR", parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        draw(g, mouseX, mouseY);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Ui.centered(g, "HUD EDITOR - Elemente ziehen, ESC zum Speichern", width / 2, height / 2, Ui.GRAY);
        for (HudModule m : Modules.HUDS) {
            if (!m.enabled) continue;
            m.render(g, width, height, true);
        }
        Modules.renderTrackers(g, width, height);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (HudModule m : Modules.HUDS) {
            if (m.enabled && Ui.inside(event.x(), event.y(), m.lastX, m.lastY, m.lastW, m.lastH)) {
                module = m;
                offX = event.x() - m.lastX;
                offY = event.y() - m.lastY;
                return true;
            }
        }
        if (!Modules.itemHud.enabled) return false;
        for (Store.Tracker t : Store.config.trackers) {
            int x = (int) (t.x * width), y = (int) (t.y * height);
            if (Ui.inside(event.x(), event.y(), x, y, 60, 22)) {
                tracker = t;
                offX = event.x() - x;
                offY = event.y() - y;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double x = Math.max(0, Math.min(1, (event.x() - offX) / width));
        double y = Math.max(0, Math.min(1, (event.y() - offY) / height));
        if (module != null) {
            module.position()[0] = x;
            module.position()[1] = y;
        } else if (tracker != null) {
            tracker.x = x;
            tracker.y = y;
        }
        Store.dirty("config");
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        module = null;
        tracker = null;
        return true;
    }
}
