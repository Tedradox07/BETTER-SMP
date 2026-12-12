package de.hugoutils.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Panel mit Kopfzeile, Zurück-Pfeil, Scrollbereich und Klickflächen. */
public abstract class BaseScreen extends Screen {
    protected interface Click {
        void click(double mx, double my, int button);
    }

    private record Area(int x, int y, int w, int h, Click click) {}

    protected final Screen parent;
    protected final String heading;
    private final List<Area> areas = new ArrayList<>();
    protected int px, py, pw, ph, scroll, maxScroll;

    protected BaseScreen(String heading, Screen parent) {
        super(Component.literal(heading));
        this.heading = heading;
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(400, width - 20);
        ph = Math.min(300, height - 20);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        areas.clear();
        Ui.box(g, px, py, pw, ph, Ui.PANEL, Ui.BORDER);
        int tx = px + 10;
        if (parent != null) {
            Ui.text(g, "<", tx, py + 9, Ui.BLUE);
            area(px + 4, py + 4, 18, 18, (x, y, b) -> onClose());
            tx += 14;
        }
        Ui.text(g, heading, tx, py + 9, Ui.WHITE);
        draw(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    protected abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY);

    protected void area(int x, int y, int w, int h, Click click) {
        areas.add(new Area(x, y, w, h, click));
    }

    protected void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mouseX, int mouseY, Runnable run) {
        boolean hover = Ui.inside(mouseX, mouseY, x, y, w, h);
        Ui.box(g, x, y, w, h, hover ? Ui.ACTIVE : Ui.TILE, hover ? Ui.ACTIVE_BORDER : Ui.BORDER);
        Ui.centered(g, Ui.fit(label, w - 4), x + w / 2, y + (h - 8) / 2, Ui.WHITE);
        area(x, y, w, h, (mx, my, b) -> run.run());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area a = areas.get(i);
            if (Ui.inside(event.x(), event.y(), a.x(), a.y(), a.w(), a.h())) {
                a.click().click(event.x(), event.y(), event.button());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (vertical * 20)));
        return true;
    }

    @Override
    public void onClose() {
        Ui.open(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
