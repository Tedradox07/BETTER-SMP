package de.hugoutils;

import de.hugoutils.mixin.ContainerScreenAccessor;
import de.hugoutils.mixin.ScreenInvoker;
import de.hugoutils.ui.Ui;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.*;
import java.util.regex.Pattern;

/** Erweiterungen für Vanilla-Screens: Inventar, Kisten, AH, Chat, Pause-Menü. */
public final class ScreenHooks {
    private static final String[] TABS = {"ALL", "TRADE/AH", "CLAN", "MSG"};
    private static int chatTab;
    private static boolean chatFiltered;
    private static String search = "";

    private ScreenHooks() {}

    public static String serverId() {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getCurrentServer();
        return server != null ? server.ip.toLowerCase(Locale.ROOT) : "singleplayer";
    }

    public static void attach(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container) container(container);
        else if (screen instanceof ChatScreen) chat(screen);
        else if (screen instanceof PauseScreen) pause(screen);
    }

    private static int screenWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    private static int screenHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    // ---------------------------------------------------------------- Container

    private static void container(AbstractContainerScreen<?> screen) {
        ContainerScreenAccessor access = (ContainerScreenAccessor) screen;
        String title = screen.getTitle().getString();
        BlockPos chest = lookedAtStorage();
        int[] ticks = {0};
        long[] confirmUntil = {0};
        Slot[] confirmSlot = {null};

        EditBox box = null;
        if (Modules.invHelper.enabled && Modules.searchBar.on()) {
            box = new EditBox(Minecraft.getInstance().font, screenWidth() / 2 - 70, screenHeight() - 22, 140, 16, Component.literal("Suche"));
            box.setHint(Component.literal("Items suchen..."));
            box.setValue(search);
            box.setResponder(s -> search = s);
            ((ScreenInvoker) screen).hugo$addWidget(box);
        }
        EditBox searchBox = box;

        ScreenEvents.afterTick(screen).register(s -> {
            if (ticks[0]++ % 10 != 2) return;
            List<ItemStack> top = new ArrayList<>();
            for (Slot slot : screen.getMenu().slots) {
                if (!(slot.container instanceof Inventory)) top.add(slot.getItem());
            }
            if (!(screen instanceof InventoryScreen)) Modules.scanMarket(title, top);
            // Nur echte Kisten-Fenster: kein Inventar, kein Server-Menü wie /ah.
            boolean storageScreen = screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen;
            if (chest != null && storageScreen && Modules.chestIndex.enabled && (top.size() == 27 || top.size() == 54)
                    && !Modules.isMarket(title)) index(chest, top);
        });

        ScreenEvents.afterExtract(screen).register((s, g, mouseX, mouseY, delta) -> {
            overlay(screen, access, g);
            Modules.renderBanner(g, screenWidth());
        });

        ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
            if (!Modules.clickProtect.enabled || screen instanceof InventoryScreen) return true;
            Slot slot = access.hugo$hoveredSlot();
            if (slot == null || !slot.hasItem() || slot.container instanceof Inventory) return true;
            PriceParser.Price price = PriceParser.find(Modules.lore(slot.getItem()));
            double limit = PriceParser.parse(Modules.priceLimit.text.trim(), null);
            if (price == null || limit < 0) return true;
            double total = price.perUnit() ? price.value() * slot.getItem().getCount() : price.value();
            if (total <= limit) return true;
            long now = System.currentTimeMillis();
            if (confirmSlot[0] == slot && now < confirmUntil[0]) {
                confirmSlot[0] = null;
                return true;
            }
            confirmSlot[0] = slot;
            confirmUntil[0] = now + 2000;
            Modules.showBanner("Teuer (" + PriceParser.format(total) + " $): nochmal klicken");
            return false;
        });

        ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
            if (searchBox != null && searchBox.isFocused()) {
                if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) return true;
                searchBox.keyPressed(event);
                return false;
            }
            Minecraft mc = Minecraft.getInstance();
            Slot slot = access.hugo$hoveredSlot();
            // Zahlentasten, Offhand-Tausch und Tastatur-Klicks sollen den Klick-Schutz nicht umgehen.
            if (Modules.clickProtect.enabled && !(screen instanceof InventoryScreen) && slot != null
                    && !(slot.container instanceof Inventory) && !Modules.lore(slot.getItem()).isEmpty()
                    && PriceParser.find(Modules.lore(slot.getItem())) != null
                    && (mc.options.keySwapOffhand.matches(event) || Arrays.stream(mc.options.keyHotbarSlots).anyMatch(k -> k.matches(event)))) {
                return false;
            }
            if (!Modules.invHelper.enabled || slot == null || !(slot.container instanceof Inventory)) return true;
            int index = slot.getContainerSlot();
            if (HugoUtils.lockKey.matches(event)) {
                if (!Store.config.lockedSlots.remove(index)) Store.config.lockedSlots.add(index);
                Store.dirty("config");
                return false;
            }
            return !(mc.options.keyDrop.matches(event) && Store.config.lockedSlots.contains(index));
        });
    }

    private static void overlay(AbstractContainerScreen<?> screen, ContainerScreenAccessor access, GuiGraphicsExtractor g) {
        if (!Modules.invHelper.enabled) return;
        String q = search.toLowerCase(Locale.ROOT).trim();
        for (Slot slot : screen.getMenu().slots) {
            int x = access.hugo$leftPos() + slot.x, y = access.hugo$topPos() + slot.y;
            if (slot.container instanceof Inventory && Store.config.lockedSlots.contains(slot.getContainerSlot())) {
                g.fill(x, y, x + 16, y + 16, Modules.lockColor.color());
            }
            if (!q.isEmpty() && slot.hasItem()
                    && slot.getItem().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) {
                g.fill(x, y, x + 16, y + 16, Modules.highlightColor.color());
            }
        }
    }

    private static BlockPos lookedAtStorage() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        Block block = mc.level.getBlockState(hit.getBlockPos()).getBlock();
        boolean storage = block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof ShulkerBoxBlock;
        return storage ? hit.getBlockPos().immutable() : null;
    }

    private static void index(BlockPos pos, List<ItemStack> stacks) {
        Store.Chest chest = new Store.Chest();
        chest.server = serverId();
        chest.dimension = Minecraft.getInstance().level.dimension().identifier().getPath();
        chest.x = pos.getX();
        chest.y = pos.getY();
        chest.z = pos.getZ();
        chest.seen = System.currentTimeMillis();
        for (ItemStack s : stacks) {
            if (!s.isEmpty()) chest.items.merge(Ui.id(s.getItem()), s.getCount(), Integer::sum);
        }
        String key = chest.server + "|" + chest.dimension + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
        Store.Chest old = Store.chests.map.get(key);
        if (old != null && old.items.equals(chest.items)) return;
        Store.chests.map.put(key, chest);
        Store.dirty("chests");
    }

    // ---------------------------------------------------------------- Chat-Tabs

    private static boolean visible(String message) {
        if (chatTab == 0 || !Modules.smartChat.enabled) return true;
        String regex = chatTab == 1 ? Modules.chatTrade.text : chatTab == 2 ? Modules.chatClan.text : Modules.chatMsg.text;
        try {
            return Pattern.compile(regex).matcher(PriceParser.clean(message)).find();
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static void applyChatFilter() {
        Minecraft.getInstance().gui.hud.getChat().setVisibleMessageFilter(m -> visible(m.content().getString()));
        chatFiltered = true;
    }

    private static void chat(Screen screen) {
        if (!Modules.smartChat.enabled) {
            if (chatFiltered) {
                chatTab = 0;
                applyChatFilter();
                chatFiltered = false;
            }
            return;
        }
        applyChatFilter();
        ScreenEvents.afterExtract(screen).register((s, g, mouseX, mouseY, delta) -> {
            for (int i = 0; i < TABS.length; i++) {
                int x = 2 + i * 58, y = screenHeight() - 28;
                Ui.box(g, x, y, 56, 13, i == chatTab ? Modules.chatActive.color() : Modules.chatIdle.color(), Ui.BORDER);
                Ui.centered(g, TABS[i], x + 28, y + 3, Modules.chatText.color());
            }
        });
        ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
            for (int i = 0; i < TABS.length; i++) {
                if (Ui.inside(event.x(), event.y(), 2 + i * 58, screenHeight() - 28, 56, 13)) {
                    chatTab = i;
                    applyChatFilter();
                    return false;
                }
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- Pause-Menü

    private static void pause(Screen screen) {
        long[] armedUntil = {0};
        ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
            AbstractWidget button = disconnectButton(screen);
            if (button == null || !Ui.inside(event.x(), event.y(), button.getX(), button.getY(), button.getWidth(), button.getHeight())) return true;
            return confirm(button, armedUntil);
        });
        ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
            AbstractWidget button = disconnectButton(screen);
            if (button == null || screen.getFocused() != button || !event.isSelection()) return true;
            return confirm(button, armedUntil);
        });
    }

    private static boolean confirm(AbstractWidget button, long[] armedUntil) {
        long now = System.currentTimeMillis();
        if (now < armedUntil[0]) return true;
        armedUntil[0] = now + 3000;
        button.setMessage(Component.literal("Wirklich trennen? Nochmal klicken"));
        return false;
    }

    private static final Map<Screen, AbstractWidget> BUTTONS = new WeakHashMap<>();

    private static AbstractWidget disconnectButton(Screen screen) {
        if (!Modules.confirmDisconnect.enabled) return null;
        AbstractWidget known = BUTTONS.get(screen);
        if (known != null && screen.children().contains(known)) return known;
        for (Object child : screen.children()) {
            if (child instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents t
                    && (t.getKey().equals("menu.disconnect") || t.getKey().equals("menu.returnToMenu"))) {
                BUTTONS.put(screen, w);
                return w;
            }
        }
        return null;
    }
}
