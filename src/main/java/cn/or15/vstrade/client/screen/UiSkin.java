package cn.or15.vstrade.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class UiSkin {
    private static final int PANEL_FILL = 0xFF3A2411;
    public static final int CAROVERSE_PANEL_BORDER = 3;
    private static final int PANEL_CORNER_W = 3;
    private static final int PANEL_CORNER_H = 3;
    private static final int PANEL_HORIZONTAL_W = 8;
    private static final int PANEL_HORIZONTAL_H = 3;
    private static final int PANEL_VERTICAL_W = 3;
    private static final int PANEL_VERTICAL_H = 8;
    private static final ResourceLocation PANEL_TOP = panel("panel_top");
    private static final ResourceLocation PANEL_DOWN = panel("panel_down");
    private static final ResourceLocation PANEL_LEFT = panel("panel_left");
    private static final ResourceLocation PANEL_RIGHT = panel("panel_right");
    private static final ResourceLocation PANEL_LEFT_TOP = panel("panel_left_top");
    private static final ResourceLocation PANEL_RIGHT_TOP = panel("panel_right_top");
    private static final ResourceLocation PANEL_LEFT_DOWN = panel("panel_left_down");
    private static final ResourceLocation PANEL_RIGHT_DOWN = panel("panel_right_down");

    private UiSkin() {
    }

    public static void drawCaroversePanel(GuiGraphics graphics, int left, int top, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        graphics.fill(left, top, left + width, top + height, PANEL_FILL);
        int edge = Math.min(CAROVERSE_PANEL_BORDER, Math.min(width, height) / 2);
        if (edge <= 0) {
            return;
        }

        int innerWidth = Math.max(0, width - edge * 2);
        int innerHeight = Math.max(0, height - edge * 2);
        RenderSystem.enableBlend();
        blitStretch(graphics, PANEL_TOP, left + edge, top, innerWidth, edge, PANEL_HORIZONTAL_W, PANEL_HORIZONTAL_H);
        blitStretch(graphics, PANEL_DOWN, left + edge, top + height - edge, innerWidth, edge, PANEL_HORIZONTAL_W, PANEL_HORIZONTAL_H);
        blitStretch(graphics, PANEL_LEFT, left, top + edge, edge, innerHeight, PANEL_VERTICAL_W, PANEL_VERTICAL_H);
        blitStretch(graphics, PANEL_RIGHT, left + width - edge, top + edge, edge, innerHeight, PANEL_VERTICAL_W, PANEL_VERTICAL_H);
        blitStretch(graphics, PANEL_LEFT_TOP, left, top, edge, edge, PANEL_CORNER_W, PANEL_CORNER_H);
        blitStretch(graphics, PANEL_RIGHT_TOP, left + width - edge, top, edge, edge, PANEL_CORNER_W, PANEL_CORNER_H);
        blitStretch(graphics, PANEL_LEFT_DOWN, left, top + height - edge, edge, edge, PANEL_CORNER_W, PANEL_CORNER_H);
        blitStretch(graphics, PANEL_RIGHT_DOWN, left + width - edge, top + height - edge, edge, edge, PANEL_CORNER_W, PANEL_CORNER_H);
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

    private static void blitStretch(GuiGraphics graphics,
                                    ResourceLocation texture,
                                    int left,
                                    int top,
                                    int width,
                                    int height,
                                    int textureWidth,
                                    int textureHeight) {
        if (width <= 0 || height <= 0 || texture == null || !hasTexture(texture)) {
            return;
        }
        graphics.blit(texture, left, top, width, height, 0.0F, 0.0F, textureWidth, textureHeight, textureWidth, textureHeight);
    }

    private static ResourceLocation panel(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/panel/" + name + ".png");
    }

    private static boolean hasTexture(ResourceLocation texture) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.getResourceManager().getResource(texture).isPresent();
    }
}
