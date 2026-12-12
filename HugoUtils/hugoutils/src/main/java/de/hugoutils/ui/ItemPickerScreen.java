package de.hugoutils.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Item-Auswahl mit Suchleiste. */
public final class ItemPickerScreen {
    private ItemPickerScreen() {}

    public static ListScreen create(Screen parent, Consumer<String> picked) {
        return new ListScreen("ITEM WÄHLEN", parent, query -> {
            List<ListScreen.Row> rows = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                String id = Ui.id(item);
                if (id.equals("minecraft:air")) continue;
                String name = Ui.name(id);
                if (!id.contains(query) && !name.toLowerCase(Locale.ROOT).contains(query)) continue;
                rows.add(new ListScreen.Row(Ui.stack(id), name, id, List.of(), () -> {
                    Ui.open(parent);
                    picked.accept(id);
                }));
                if (rows.size() >= 80) break;
            }
            return rows;
        }, List.of());
    }
}
