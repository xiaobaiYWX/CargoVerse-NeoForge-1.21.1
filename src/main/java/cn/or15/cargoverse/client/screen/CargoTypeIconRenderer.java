package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

final class CargoTypeIconRenderer {
    private static final int ICON_SIZE = 18;
    private static final int STEP_X = 21;
    private static final int STEP_Y = 19;
    private static final Map<String, Size> SIZES = Map.ofEntries(
        size("none", 51, 50), size("agriculture", 53, 57), size("livestock", 51, 56),
        size("ore", 51, 56), size("wood", 52, 59), size("stone", 53, 59),
        size("fuel_resource", 51, 58), size("textile", 51, 55), size("security", 52, 62),
        size("component", 53, 58), size("machinery", 54, 61), size("electronics", 51, 60),
        size("chemical", 53, 62), size("construction", 53, 58), size("structural_module", 51, 62),
        size("supplies", 51, 60), size("medical", 52, 62), size("luxury", 51, 61),
        size("research_sample", 52, 61), size("data", 51, 61), size("experimental", 51, 63)
    );

    private CargoTypeIconRenderer() {
    }

    static Component render(GuiGraphics graphics, List<String> cargoTypes, int x, int y, int width,
                            int mouseX, int mouseY) {
        if (cargoTypes == null || cargoTypes.isEmpty()) return null;
        int columns = Math.max(1, width / STEP_X);
        Component hovered = null;
        for (int i = 0; i < cargoTypes.size(); i++) {
            String type = CargoType.normalize(cargoTypes.get(i));
            Size source = SIZES.getOrDefault(type, SIZES.get("none"));
            int cellX = x + (i % columns) * STEP_X;
            int cellY = y + (i / columns) * STEP_Y;
            int drawW = ICON_SIZE;
            int drawH = Math.max(1, Math.round(ICON_SIZE * source.height / (float) source.width));
            if (drawH > ICON_SIZE) {
                drawW = Math.max(1, Math.round(ICON_SIZE * source.width / (float) source.height));
                drawH = ICON_SIZE;
            }
            int drawX = cellX + (ICON_SIZE - drawW) / 2;
            int drawY = cellY + (ICON_SIZE - drawH) / 2;
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/block/decal/" + type + ".png");
            graphics.blit(texture, drawX, drawY, drawW, drawH, 0.0F, 0.0F,
                source.width, source.height, source.width, source.height);
            if (mouseX >= cellX && mouseX < cellX + ICON_SIZE && mouseY >= cellY && mouseY < cellY + ICON_SIZE) {
                hovered = Component.translatable(CargoType.translationKey(type));
            }
        }
        return hovered;
    }

    private static Map.Entry<String, Size> size(String id, int width, int height) {
        return Map.entry(id, new Size(width, height));
    }

    private record Size(int width, int height) {
    }
}
