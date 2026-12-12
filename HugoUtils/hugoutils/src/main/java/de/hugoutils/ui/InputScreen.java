package de.hugoutils.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Einzeilige Texteingabe. */
public class InputScreen extends BaseScreen {
    private final Consumer<String> done;
    private String value;

    public InputScreen(String title, String initial, Consumer<String> done, Screen parent) {
        super(title, parent);
        this.value = initial;
        this.done = done;
    }

    @Override
    protected void init() {
        super.init();
        EditBox box = new EditBox(font, px + 10, py + 30, pw - 20, 18, Component.literal(heading));
        box.setMaxLength(512);
        box.setValue(value);
        box.setResponder(s -> value = s);
        addRenderableWidget(box);
        setInitialFocus(box);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        button(g, px + 10, py + 56, 80, 18, "OK", mouseX, mouseY, this::confirm);
    }

    private void confirm() {
        done.accept(value);
        onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN) {
            confirm();
            return true;
        }
        return super.keyPressed(event);
    }
}
