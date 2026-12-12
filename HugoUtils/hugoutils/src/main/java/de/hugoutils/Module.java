package de.hugoutils;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.KeyMapping;

import java.util.ArrayList;
import java.util.List;

/** Ein Modul mit seinen Einstellungen. */
public class Module {
    public enum Type { CATEGORY, SLIDER, CHOICE, CHECK, COLOR, TEXT, KEY, ACTION }

    public static final class Setting {
        public final Type type;
        public final String label;
        public double num, def, min, max, step;
        public String text = "", defText = "";
        public String[] options;
        public KeyMapping key;
        public Runnable action;

        private Setting(Type type, String label) {
            this.type = type;
            this.label = label;
        }

        public boolean on() { return num != 0; }
        public int color() { return (int) (long) num; }
        public int intValue() { return (int) Math.round(num); }
    }

    public final String id, title, description, icon;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;

    public Module(String id, String title, String description, String icon) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.icon = icon;
    }

    private Setting add(Type type, String label) {
        Setting s = new Setting(type, label);
        settings.add(s);
        return s;
    }

    public void category(String name) { add(Type.CATEGORY, name); }

    public Setting slider(String label, double def, double min, double max, double step) {
        Setting s = add(Type.SLIDER, label);
        s.num = s.def = def;
        s.min = min;
        s.max = max;
        s.step = step;
        return s;
    }

    public Setting choice(String label, int def, String... options) {
        Setting s = add(Type.CHOICE, label);
        s.num = s.def = def;
        s.options = options;
        return s;
    }

    public Setting check(String label, boolean def) {
        Setting s = add(Type.CHECK, label);
        s.num = s.def = def ? 1 : 0;
        return s;
    }

    public Setting color(String label, int argb) {
        Setting s = add(Type.COLOR, label);
        s.num = s.def = argb & 0xFFFFFFFFL;
        return s;
    }

    public Setting text(String label, String def) {
        Setting s = add(Type.TEXT, label);
        s.text = s.defText = def;
        return s;
    }

    public void key(String label, KeyMapping mapping) {
        add(Type.KEY, label).key = mapping;
    }

    public void action(String label, Runnable action) {
        add(Type.ACTION, label).action = action;
    }

    public void load(JsonObject o) {
        if (o == null) return;
        if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
        for (Setting s : settings) {
            if (!o.has(s.label) || s.type == Type.CATEGORY || s.type == Type.KEY || s.type == Type.ACTION) continue;
            try {
                if (s.type == Type.TEXT) s.text = o.get(s.label).getAsString();
                else s.num = o.get(s.label).getAsDouble();
                if (s.type == Type.SLIDER) s.num = Math.max(s.min, Math.min(s.max, s.num));
                if (s.type == Type.CHOICE && (s.num < 0 || s.num >= s.options.length)) s.num = s.def;
            } catch (RuntimeException e) {
                HugoUtils.LOG.warn("Ungültiger Wert für {}", s.label);
            }
        }
    }

    public void save() {
        JsonObject o = new JsonObject();
        o.add("enabled", new JsonPrimitive(enabled));
        for (Setting s : settings) {
            if (s.type == Type.CATEGORY || s.type == Type.KEY || s.type == Type.ACTION) continue;
            o.add(s.label, s.type == Type.TEXT ? new JsonPrimitive(s.text) : new JsonPrimitive(s.num));
        }
        Store.config.modules.put(id, o);
        Store.dirty("config");
    }
}
