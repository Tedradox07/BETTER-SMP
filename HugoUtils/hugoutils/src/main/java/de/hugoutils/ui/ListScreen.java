package de.hugoutils.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Function;

/** Durchsuchbare Liste mit Zeilen-Buttons. */
public class ListScreen extends BaseScreen {
    /** color != 0 zeichnet ein Farbquadrat statt eines Text-Buttons. */
    public record Action(String label, int color, Runnable run) {
        public Action(String label, Runnable run) { this(label, 0, run); }
    }

    public record Row(ItemStack icon, String title, String subtitle, List<Action> actions, Runnable click) {}

    private final Function<String, List<Row>> rows;
    private final List<Action> footer;
    private String query = "";

    public ListScreen(String title, Screen parent, Function<String, List<Row>> rows, List<Action> footer) {
        super(title, parent);
        this.rows = rows;
        this.footer = footer;
    }

    @Override
    protected void init() {
        super.init();
        EditBox box = new EditBox(font, px + 10, py + 24, pw - 20, 16, Component.literal("Suche"));
        box.setHint(Component.literal("Suchen..."));
        box.setValue(query);
        box.setResponder(s -> {
            query = s;
            scroll = 0;
        });
        addRenderableWidget(box);
        setInitialFocus(box);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<Row> list = rows.apply(query.toLowerCase(java.util.Locale.ROOT).trim());
        int top = py + 44, bottom = py + ph - (footer.isEmpty() ? 6 : 28);
        maxScroll = Math.max(0, list.size() * 24 - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
        if (list.isEmpty()) Ui.centered(g, "Keine Einträge", px + pw / 2, top + 10, Ui.GRAY);
        g.enableScissor(px, top, px + pw, bottom);
        for (int i = Math.max(0, scroll / 24); i < list.size(); i++) {
            int y = top + i * 24 - scroll;
            if (y > bottom) break;
            Row r = list.get(i);
            boolean clickable = y >= top - 6 && y + 16 <= bottom;
            Ui.box(g, px + 8, y, pw - 16, 22, Ui.TILE, Ui.BORDER);
            if (r.click() != null && clickable) area(px + 8, y, pw - 16, 22, (mx, my, b) -> r.click().run());
            int bx = px + pw - 12;
            for (int a = r.actions().size() - 1; a >= 0; a--) {
                Action action = r.actions().get(a);
                if (action.color() != 0) {
                    bx -= 14;
                    Ui.box(g, bx, y + 4, 14, 14, action.color(), Ui.GRAY);
                    if (clickable) area(bx, y + 4, 14, 14, (mx, my, b) -> action.run().run());
                } else {
                    int w = Ui.width(action.label()) + 8;
                    bx -= w;
                    Ui.box(g, bx, y + 4, w, 14, Ui.PANEL, Ui.ACTIVE_BORDER);
                    Ui.text(g, action.label(), bx + 4, y + 7, Ui.WHITE);
                    if (clickable) area(bx, y + 4, w, 14, (mx, my, b) -> action.run().run());
                }
                bx -= 3;
            }
            int tx = px + 12;
            if (r.icon() != null) {
                Ui.item(g, r.icon(), tx, y + 3);
                tx += 20;
            }
            Ui.text(g, Ui.fit(r.title(), bx - tx), tx, y + 3, Ui.WHITE);
            Ui.text(g, Ui.fit(r.subtitle(), bx - tx), tx, y + 13, Ui.GRAY);
        }
        g.disableScissor();
        int x = px + 8;
        for (Action a : footer) {
            int w = Ui.width(a.label()) + 16;
            button(g, x, py + ph - 24, w, 18, a.label(), mouseX, mouseY, a.run());
            x += w + 4;
        }
    }
}
