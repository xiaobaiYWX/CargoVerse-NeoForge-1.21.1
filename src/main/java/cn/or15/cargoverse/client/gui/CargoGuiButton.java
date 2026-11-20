package cn.or15.cargoverse.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Draws one button face and uses the same rectangle for feedback and release activation. */
public class CargoGuiButton extends Button {
    private static final ResourceLocation NORMAL = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation DISABLED = ResourceLocation.withDefaultNamespace("widget/button_disabled");
    private boolean pressed;

    public CargoGuiButton(int x, int y, int width, int height, Component label, OnPress action) {
        super(x, y, width, height, label, action, DEFAULT_NARRATION);
    }

    public static CargoGuiButton atlas(int x, int y, int width, int height, Component label, Runnable action) {
        return new CargoGuiButton(x, y, width, height, label, button -> action.run()) {
            @Override protected void renderFace(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                if (!active) graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x88000000);
            }
        };
    }

    @Override public void onClick(double mouseX, double mouseY) { pressed = true; }

    @Override public void onRelease(double mouseX, double mouseY) {
        boolean activate = pressed && clicked(mouseX, mouseY);
        pressed = false;
        if (activate) onPress();
    }

    @Override protected final void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderFace(graphics, mouseX, mouseY, partialTick);
        if (pressed && !GuiButtonFeedback.leftDown()) pressed = false;
        boolean hovered = isHovered();
        boolean keyboardFocus = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        if (active) GuiButtonFeedback.draw(graphics, getX(), getY(), getWidth(), getHeight(),
            hovered || keyboardFocus, pressed && hovered);
    }

    protected void renderFace(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blitSprite(active ? NORMAL : DISABLED, getX(), getY(), getWidth(), getHeight());
        renderString(graphics, Minecraft.getInstance().font, active ? 0xFFFFFFFF : 0xFFA0A0A0);
    }
}
