package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class UiSkin {
    private static final int PANEL_FILL = CargoUiPalette.PANEL_BACKGROUND;
    public static final int CAROVERSE_PANEL_BORDER = 3;
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/shared/menu_widgets.png");
    private static final GuiAtlasRegion PANEL_TOP = new GuiAtlasRegion(2, 2, 8, 3);
    private static final GuiAtlasRegion PANEL_DOWN = new GuiAtlasRegion(14, 2, 8, 3);
    private static final GuiAtlasRegion PANEL_LEFT = new GuiAtlasRegion(2, 9, 3, 8);
    private static final GuiAtlasRegion PANEL_RIGHT = new GuiAtlasRegion(9, 9, 3, 8);
    private static final GuiAtlasRegion PANEL_LEFT_TOP = new GuiAtlasRegion(16, 9, 3, 3);
    private static final GuiAtlasRegion PANEL_RIGHT_TOP = new GuiAtlasRegion(23, 9, 3, 3);
    private static final GuiAtlasRegion PANEL_LEFT_DOWN = new GuiAtlasRegion(16, 16, 3, 3);
    private static final GuiAtlasRegion PANEL_RIGHT_DOWN = new GuiAtlasRegion(23, 16, 3, 3);

    private UiSkin() {
    }

    public static void drawCargoVersePanel(GuiGraphics graphics, int left, int top, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        graphics.fill(left, top, left + width, top + height, PANEL_FILL);
        int edge = Math.min(CAROVERSE_PANEL_BORDER, Math.min(width, height) / 2);
        if (edge <= 0 || !hasTexture(ATLAS)) {
            return;
        }

        int innerWidth = Math.max(0, width - edge * 2);
        int innerHeight = Math.max(0, height - edge * 2);
        RenderSystem.enableBlend();
        PANEL_TOP.draw(graphics, ATLAS, left + edge, top, innerWidth, edge);
        PANEL_DOWN.draw(graphics, ATLAS, left + edge, top + height - edge, innerWidth, edge);
        PANEL_LEFT.draw(graphics, ATLAS, left, top + edge, edge, innerHeight);
        PANEL_RIGHT.draw(graphics, ATLAS, left + width - edge, top + edge, edge, innerHeight);
        PANEL_LEFT_TOP.draw(graphics, ATLAS, left, top, edge, edge);
        PANEL_RIGHT_TOP.draw(graphics, ATLAS, left + width - edge, top, edge, edge);
        PANEL_LEFT_DOWN.draw(graphics, ATLAS, left, top + height - edge, edge, edge);
        PANEL_RIGHT_DOWN.draw(graphics, ATLAS, left + width - edge, top + height - edge, edge, edge);
    }

    private static boolean hasTexture(ResourceLocation texture) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.getResourceManager().getResource(texture).isPresent();
    }
}
