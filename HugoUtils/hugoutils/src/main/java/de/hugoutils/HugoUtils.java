package de.hugoutils;

import com.mojang.blaze3d.platform.InputConstants;
import de.hugoutils.ui.ListScreen;
import de.hugoutils.ui.MenuScreen;
import de.hugoutils.ui.QuickScreen;
import de.hugoutils.ui.StockScreen;
import de.hugoutils.ui.Ui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HugoUtils implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("hugoutils");

    public static KeyMapping menuKey, stockKey, receiptKey, shoppingKey, chestKey, quickKey, farmToggleKey, farmResetKey, lockKey;
    private static KeyMapping.Category category;
    private int ticks;

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hugoutils." + name, InputConstants.Type.KEYSYM, code, category));
    }

    @Override
    public void onInitializeClient() {
        category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("hugoutils", "main"));
        int none = InputConstants.UNKNOWN.getValue();
        menuKey = key("menu", InputConstants.KEY_RSHIFT);
        stockKey = key("stock", InputConstants.KEY_M);
        receiptKey = key("receipts", InputConstants.KEY_K);
        shoppingKey = key("shopping", InputConstants.KEY_G);
        chestKey = key("chests", InputConstants.KEY_J);
        quickKey = key("quick", InputConstants.KEY_V);
        farmToggleKey = key("farm_toggle", none);
        farmResetKey = key("farm_reset", none);
        lockKey = key("slot_lock", InputConstants.KEY_H);

        Store.load();
        Modules.init();

        ClientTickEvents.START_CLIENT_TICK.register(mc -> Modules.startTick(mc));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) Ui.open(new MenuScreen(null));
            while (stockKey.consumeClick()) if (Modules.stock.enabled) Ui.open(new StockScreen(null));
            while (receiptKey.consumeClick()) if (Modules.receipt.enabled) Ui.open(Modules.receiptList(null));
            while (shoppingKey.consumeClick()) if (Modules.shopping.enabled) Ui.open(Modules.shoppingList(null));
            while (chestKey.consumeClick()) if (Modules.chestIndex.enabled) Ui.open(Modules.chestList(null));
            while (quickKey.consumeClick()) if (Modules.quickActions.enabled) Ui.open(new QuickScreen(null));
            while (farmToggleKey.consumeClick()) Modules.farmToggle();
            while (farmResetKey.consumeClick()) Modules.farmReset();
            Modules.endTick(mc);
            if (++ticks % 100 == 0) Store.flush();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Store.flush());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("hugoutils", "hud"),
                (graphics, delta) -> Modules.renderHud(graphics));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> Modules.tooltip(stack, lines));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Modules.message(message.getString());
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> ScreenHooks.attach(screen));
    }
}
