package cn.or15.cargoverse.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

public final class GuiExitKey {
    public static boolean matches(Minecraft client, int keyCode, int scanCode) {
        return keyCode == GLFW.GLFW_KEY_E || client != null && client.options.keyInventory.matches(keyCode, scanCode);
    }

    public static boolean handle(Screen screen, Minecraft client, int keyCode, int scanCode, int modifiers, Runnable exit) {
        if (!matches(client, keyCode, scanCode)) return false;
        if (screen.getFocused() instanceof EditBox field && field.canConsumeInput()) {
            field.keyPressed(keyCode, scanCode, modifiers);
        } else exit.run();
        return true;
    }

    public static void blurInputOutside(Screen screen, double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen.getFocused() instanceof EditBox field
            && !field.isMouseOver(mouseX, mouseY)) screen.setFocused(null);
    }

    private GuiExitKey() {}
}
