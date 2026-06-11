package cn.or15.vstrade.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class UiSkin {
    private UiSkin() {
    }

    public static void drawPanel(GuiGraphics graphics, ResourceLocation texture, int left, int top, int width, int height) {
        if (texture != null && hasTexture(texture)) {
            RenderSystem.enableBlend();
            graphics.blit(texture, left, top, 0, 0, width, height, width, height);
            return;
        }

        graphics.fill(left, top, left + width, top + height, 0xEE1C1C1C);
        graphics.fill(left + 4, top + 4, left + width - 4, top + height - 4, 0xFF2B2B2B);
    }

    public static void drawInset(GuiGraphics graphics, ResourceLocation texture, int left, int top, int width, int height) {
        if (texture != null && hasTexture(texture)) {
            RenderSystem.enableBlend();
            graphics.blit(texture, left, top, 0, 0, width, height, width, height);
            return;
        }

        graphics.fill(left, top, left + width, top + height, 0xFF101010);
    }

    private static boolean hasTexture(ResourceLocation texture) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.getResourceManager().getResource(texture).isPresent();
    }
}
