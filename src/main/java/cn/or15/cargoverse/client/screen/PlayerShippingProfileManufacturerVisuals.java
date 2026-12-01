package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Map;

/** Regions in the shared manufacturer logo atlas. */
final class PlayerShippingProfileManufacturerVisuals {
    static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "textures/gui/shared/manufacturer_logos.png");
    static final int ATLAS_SIZE = 1024;

    private static final Map<String, Visual> BY_CODE = Map.of(
        "AUI", visual("Aether Union Industries", 768, 528, 0, 0),
        "BDS", visual("Bastion Defense Systems", 256, 528, 0, 182),
        "DMC", visual("Deepcore Mining Corporation", 768, 272, 0, 91),
        "HEC", visual("Helios Energy Corporation", 256, 272, 271, 91),
        "HRI", visual("Horizon Research Institute", 512, 272, 542, 91),
        "REX", visual("Remnant Exchange", 0, 528, 271, 182),
        "SPL", visual("Skyport Logistics", 512, 528, 271, 0),
        "VBS", visual("Verdant BioSystems", 0, 272, 542, 0)
    );

    private PlayerShippingProfileManufacturerVisuals() {
    }

    static Visual find(String code) {
        if (code == null) return null;
        return BY_CODE.get(code.toUpperCase(Locale.ROOT));
    }

    private static Visual visual(String englishName, int logoU, int logoV,
                                 int wordmarkU, int wordmarkV) {
        return new Visual(new Region(logoU, logoV, 256, 256),
            new Region(wordmarkU, wordmarkV, 270, 90), englishName);
    }

    record Region(int u, int v, int width, int height) {
    }

    record Visual(Region logo, Region wordmark, String englishName) {
    }
}
