package cn.or15.cargoverse.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public record GuiAtlasRegion(int u, int v, int width, int height) {
    public static final int SIZE = 256;

    public void draw(GuiGraphics graphics, ResourceLocation atlas, int x, int y) {
        draw(graphics, atlas, x, y, width, height);
    }

    public void draw(GuiGraphics graphics, ResourceLocation atlas, int x, int y, int drawWidth, int drawHeight) {
        graphics.blit(atlas, x, y, drawWidth, drawHeight, u, v, width, height, SIZE, SIZE);
    }
}
