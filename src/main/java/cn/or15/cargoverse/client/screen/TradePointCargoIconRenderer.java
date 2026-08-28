package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class TradePointCargoIconRenderer {
    private TradePointCargoIconRenderer() {}

    public static void render(GuiGraphics graphics, String cargoGood,
                              int x, int y, int size) {
        var cargoClass = CargoGood.cargoClass(cargoGood);
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
            "cargoverse", cargoClass.iconTexturePath());
        int sourceWidth = cargoClass.iconWidth(), sourceHeight = cargoClass.iconHeight();
        float scale = size / (float) Math.max(sourceWidth, sourceHeight);
        int drawWidth = Math.max(1, Math.round(sourceWidth * scale));
        int drawHeight = Math.max(1, Math.round(sourceHeight * scale));
        graphics.blit(texture, x + (size - drawWidth) / 2, y + (size - drawHeight) / 2,
            drawWidth, drawHeight, 0.0F, 0.0F, sourceWidth, sourceHeight, sourceWidth, sourceHeight);
    }
}
