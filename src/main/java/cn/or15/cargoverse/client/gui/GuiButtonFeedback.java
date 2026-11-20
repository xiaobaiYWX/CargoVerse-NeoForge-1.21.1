package cn.or15.cargoverse.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Shared pointer feedback for GUI widgets and controls drawn directly from an atlas. */
public final class GuiButtonFeedback {
    private static final int OUTLINE = 0xFFFFFFFF;
    private static final int PRESS_MASK = 0x55000000;

    public static boolean leftDown() {
        var client = Minecraft.getInstance();
        return client.isWindowActive()
            && GLFW.glfwGetMouseButton(client.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    public static void draw(GuiGraphics graphics, int x, int y, int width, int height, boolean hovered) {
        if (hovered) draw(graphics, x, y, width, height, true, leftDown());
    }

    public static void draw(GuiGraphics graphics, int x, int y, int width, int height, boolean highlighted, boolean pressed) {
        if (pressed) graphics.fill(x, y, x + width, y + height, PRESS_MASK);
        if (highlighted) graphics.renderOutline(x, y, width, height, OUTLINE);
    }

    public static boolean contains(int x, int y, int width, int height, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private GuiButtonFeedback() {}
}
