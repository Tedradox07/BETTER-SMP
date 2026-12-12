package de.hugoutils.ui;

import de.hugoutils.Modules;
import de.hugoutils.Store;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Schnellwahl-Kacheln für Server-Menüs. */
public class QuickScreen extends BaseScreen {
    public QuickScreen(Screen parent) {
        super("QUICK ACTIONS", parent);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int tw = (pw - 28) / 3;
        for (int i = 0; i < Store.config.quick.size(); i++) {
            Store.Quick q = Store.config.quick.get(i);
            int x = px + 8 + (i % 3) * (tw + 6), y = py + 26 + (i / 3) * 34;
            if (y + 30 > py + ph - 28) break;
            boolean hover = Ui.inside(mouseX, mouseY, x, y, tw, 30);
            Ui.box(g, x, y, tw, 30, hover ? Modules.quickTile.color() : Ui.TILE, Modules.quickBorder.color());
            Ui.centered(g, Ui.fit(q.label, tw - 6), x + tw / 2, y + 6, Ui.WHITE);
            Ui.centered(g, Ui.fit("/" + q.command, tw - 6), x + tw / 2, y + 18, Ui.GRAY);
            area(x, y, tw, 30, (mx, my, b) -> {
                Ui.open(null);
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && !q.command.isBlank()) mc.player.connection.sendCommand(q.command);
            });
        }
        button(g, px + 8, py + ph - 24, 100, 18, "BEARBEITEN", mouseX, mouseY, () -> Ui.open(Modules.quickEditor(this)));
    }
}
