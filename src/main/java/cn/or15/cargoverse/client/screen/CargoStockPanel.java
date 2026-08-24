package cn.or15.cargoverse.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Draws the fixed five-segment stock indicator. */
final class CargoStockPanel {
    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/cargo_stock/cargo_icon.png");
    private static final int SOURCE_SIZE = 209, SIZE = 17, STEP_X = 17, SEGMENTS = 5;

    private CargoStockPanel() {}

    static void render(GuiGraphics graphics, int remainingStock, int x, int y) {
        int filled = remainingStock < 0 ? SEGMENTS : Math.max(0, Math.min(SEGMENTS, remainingStock));
        for (int i = 0; i < SEGMENTS; i++) {
            boolean active = i < filled;
            if (!active) { RenderSystem.enableBlend(); RenderSystem.setShaderColor(1, 1, 1, 0.24F); }
            graphics.blit(ICON, x + i * STEP_X, y,
                SIZE, SIZE, 0, 0, SOURCE_SIZE, SOURCE_SIZE, SOURCE_SIZE, SOURCE_SIZE);
            if (!active) RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
}
