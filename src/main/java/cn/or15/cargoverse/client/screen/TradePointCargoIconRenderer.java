package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

public final class TradePointCargoIconRenderer {
    private TradePointCargoIconRenderer() {}

    public static void render(GuiGraphics graphics, String cargoType,
                              int x, int y, int size) {
        String id = CargoType.normalize(cargoType).toLowerCase(Locale.ROOT);
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
            "cargoverse", "textures/gui/cargo_type/" + id + ".png");
        int[] source = sourceSize(id);
        graphics.blit(texture, x, y, size, size, 0.0F, 0.0F,
            source[0], source[1], source[0], source[1]);
    }

    private static int[] sourceSize(String cargoType) {
        return switch (cargoType) {
            case "agriculture" -> new int[]{53, 57};
            case "chemical" -> new int[]{53, 62};
            case "component", "construction" -> new int[]{53, 58};
            case "data", "luxury" -> new int[]{51, 61};
            case "electronics" -> new int[]{51, 60};
            case "experimental" -> new int[]{51, 63};
            case "fuel_resource" -> new int[]{51, 58};
            case "livestock", "ore" -> new int[]{51, 56};
            case "machinery" -> new int[]{54, 61};
            case "medical", "security" -> new int[]{52, 62};
            case "research_sample" -> new int[]{52, 61};
            case "stone" -> new int[]{53, 59};
            case "structural_module" -> new int[]{51, 62};
            case "supplies" -> new int[]{51, 60};
            case "textile" -> new int[]{51, 55};
            case "wood" -> new int[]{52, 59};
            default -> new int[]{51, 50};
        };
    }
}
