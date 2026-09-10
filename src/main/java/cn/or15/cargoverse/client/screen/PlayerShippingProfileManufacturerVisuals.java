package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Map;

/** Fixed client assets used by the built-in manufacturer profile pages. */
final class PlayerShippingProfileManufacturerVisuals {
    private static final Map<String, Visual> BY_CODE = Map.of(
        "AUI", visual("aui", "Aether Union Industries", 290, 247, 280, 95),
        "BDS", visual("bds", "Bastion Defense Systems", 248, 262, 282, 94),
        "DMC", visual("dmc", "Deepcore Mining Corporation", 282, 264, 280, 94),
        "HEC", visual("hec", "Helios Energy Corporation", 270, 271, 286, 95),
        "HRI", visual("hri", "Horizon Research Institute", 250, 274, 280, 95),
        "REX", visual("rex", "Remnant Exchange", 289, 227, 300, 100),
        "SPL", visual("spl", "Skyport Logistics", 275, 224, 280, 95),
        "VBS", visual("vbs", "Verdant BioSystems", 285, 184, 278, 93)
    );

    private PlayerShippingProfileManufacturerVisuals() {
    }

    static Visual find(String code) {
        if (code == null) return null;
        return BY_CODE.get(code.toUpperCase(Locale.ROOT));
    }

    private static Visual visual(String path, String englishName,
                                 int logoWidth, int logoHeight,
                                 int wordmarkWidth, int wordmarkHeight) {
        String prefix = "textures/gui/player_shipping_profile/manufacturers/"
            + path + "/";
        return new Visual(texture(prefix + "logo.png"),
            texture(prefix + "wordmark.png"), englishName, logoWidth,
            logoHeight, wordmarkWidth, wordmarkHeight);
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            path);
    }

    record Visual(ResourceLocation logo, ResourceLocation wordmark,
                  String englishName, int logoWidth, int logoHeight,
                  int wordmarkWidth, int wordmarkHeight) {
    }
}
