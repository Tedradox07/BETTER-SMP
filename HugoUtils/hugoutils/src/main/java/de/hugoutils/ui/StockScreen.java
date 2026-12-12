package de.hugoutils.ui;

import de.hugoutils.Modules;
import de.hugoutils.PriceParser;
import de.hugoutils.Store;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.text.SimpleDateFormat;
import java.util.*;

/** Börsen-Ansicht: Preisverlauf je Item, getrennt nach AH und Orders. */
public class StockScreen extends BaseScreen {
    private String query = "", selected;
    private boolean orders, candles;

    public StockScreen(Screen parent) {
        super("STOCK MARKET", parent);
    }

    @Override
    protected void init() {
        super.init();
        pw = Math.min(520, width - 10);
        ph = height - 20;
        px = (width - pw) / 2;
        py = 10;
        EditBox box = new EditBox(font, px + 8, py + 24, 140, 16, Component.literal("Suche"));
        box.setHint(Component.literal("Suchen..."));
        box.setValue(query);
        box.setResponder(s -> {
            query = s;
            scroll = 0;
        });
        addRenderableWidget(box);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<String> ids = new ArrayList<>();
        for (String id : Store.market.items.keySet()) {
            if (id.contains(q) || Ui.name(id).toLowerCase(Locale.ROOT).contains(q)) ids.add(id);
        }
        Collections.sort(ids);
        if (selected == null && !ids.isEmpty()) selected = ids.get(0);
        int top = py + 44, bottom = py + ph - 8;
        maxScroll = Math.max(0, ids.size() * 20 - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
        g.enableScissor(px, top, px + 150, bottom);
        for (int i = scroll / 20; i < ids.size(); i++) {
            int y = top + i * 20 - scroll;
            if (y > bottom) break;
            String id = ids.get(i);
            boolean active = id.equals(selected);
            Ui.box(g, px + 8, y, 140, 18, active ? Ui.ACTIVE : Ui.TILE, active ? Ui.ACTIVE_BORDER : Ui.BORDER);
            Ui.item(g, Ui.stack(id), px + 10, y + 1);
            Ui.text(g, Ui.fit(Ui.name(id), 116), px + 28, y + 5, Ui.WHITE);
            if (y >= top - 4 && y + 14 <= bottom) area(px + 8, y, 140, 18, (mx, my, b) -> selected = id);
        }
        g.disableScissor();

        int x = px + 156, w = pw - 164;
        if (selected == null) {
            Ui.text(g, "Noch keine Daten.", x, top, Ui.GRAY);
            Ui.text(g, "Öffne /ah oder /orders.", x, top + 11, Ui.GRAY);
            return;
        }
        button(g, x, py + 24, 70, 16, orders ? "ORDERS" : "AH", mouseX, mouseY, () -> orders = !orders);
        button(g, x + 74, py + 24, 70, 16, candles ? "KERZEN" : "LINIE", mouseX, mouseY, () -> candles = !candles);
        Ui.text(g, Ui.fit(Ui.name(selected), w), x, top, Ui.WHITE);
        int y = top + 12;
        for (boolean kind : new boolean[]{false, true}) {
            summary(g, kind ? "ORDERS" : "AH", points(kind), x, y);
            y += 22;
        }
        chart(g, points(orders), x, y + 4, w, bottom - y - 16);
    }

    private List<Store.Point> points(boolean order) {
        List<Store.Point> out = new ArrayList<>();
        for (Store.Point p : Store.market.items.getOrDefault(selected, List.of())) if (p.order == order) out.add(p);
        return out;
    }

    private void summary(GuiGraphicsExtractor g, String label, List<Store.Point> p, int x, int y) {
        if (p.isEmpty()) {
            Ui.text(g, label + ": keine Daten", x, y, Ui.GRAY);
            return;
        }
        double sum = 0, min = Double.MAX_VALUE;
        for (Store.Point point : p) {
            sum += point.p;
            min = Math.min(min, point.p);
        }
        Ui.text(g, label + ": Ø " + PriceParser.format(sum / p.size()) + " $  Tief " + PriceParser.format(min) + " $", x, y, Ui.WHITE);
        double first = p.get(0).p, last = p.get(p.size() - 1).p;
        double change = first == 0 ? 0 : (last - first) / first * 100;
        Ui.text(g, "Aktuell " + PriceParser.format(last) + " $  " + (change >= 0 ? "▲ +" : "▼ ")
                        + String.format(Locale.GERMANY, "%.1f%%", change), x, y + 10,
                change >= 0 ? Modules.upColor.color() : Modules.downColor.color());
    }

    private void chart(GuiGraphicsExtractor g, List<Store.Point> p, int x, int y, int w, int h) {
        if (h < 20) return;
        Ui.box(g, x, y, w, h, 0xFF101010, Ui.BORDER);
        if (p.isEmpty()) return;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Store.Point point : p) {
            min = Math.min(min, point.p);
            max = Math.max(max, point.p);
        }
        if (max == min) {
            max += 1;
            min -= 1;
        }
        double range = max - min;
        double lo = min;
        int inner = w - 6, gh = h - 8;
        if (candles) {
            int n = Math.min(p.size(), inner / 6);
            for (int i = 0; i < n; i++) {
                List<Store.Point> part = p.subList(i * p.size() / n, (i + 1) * p.size() / n);
                double open = part.get(0).p, close = part.get(part.size() - 1).p, high = open, low = open;
                for (Store.Point point : part) {
                    high = Math.max(high, point.p);
                    low = Math.min(low, point.p);
                }
                int cx = x + 3 + i * 6;
                int color = close >= open ? Modules.upColor.color() : Modules.downColor.color();
                int yo = y + 4 + gh - (int) ((open - lo) / range * gh), yc = y + 4 + gh - (int) ((close - lo) / range * gh);
                g.fill(cx + 2, y + 4 + gh - (int) ((high - lo) / range * gh), cx + 3, y + 5 + gh - (int) ((low - lo) / range * gh), color);
                g.fill(cx, Math.min(yo, yc), cx + 5, Math.max(yo, yc) + 1, color);
            }
        } else {
            int color = Modules.chartColor.color();
            int prev = -1;
            for (int i = 0; i <= inner; i++) {
                double pos = inner == 0 ? 0 : (double) i / inner * (p.size() - 1);
                int a = (int) pos;
                int b = Math.min(p.size() - 1, a + 1);
                double v = p.get(a).p + (p.get(b).p - p.get(a).p) * (pos - a);
                int vy = y + 4 + gh - (int) ((v - lo) / range * gh);
                g.fill(x + 3 + i, prev < 0 ? vy : Math.min(vy, prev), x + 4 + i, (prev < 0 ? vy : Math.max(vy, prev)) + 1, color);
                prev = vy;
            }
        }
        Ui.text(g, PriceParser.format(max) + " $", x + 4, y + 4, Ui.GRAY);
        Ui.text(g, PriceParser.format(min) + " $", x + 4, y + h - 11, Ui.GRAY);
        SimpleDateFormat f = new SimpleDateFormat("dd.MM. HH:mm");
        Ui.text(g, f.format(new Date(p.get(0).t)), x, y + h + 3, Ui.GRAY);
        String end = f.format(new Date(p.get(p.size() - 1).t));
        Ui.text(g, end, x + w - Ui.width(end), y + h + 3, Ui.GRAY);
    }
}
