package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Catalog of reusable slider controls. */
public final class WorldUiSliderComponents {
    public static final WorldUiSliderComponent HORIZONTAL =
        new WorldUiSliderComponent(model("track"), model("slider"),
            1.0D, 1.0D, 2.5D, 480.0D);

    public static List<ResourceLocation> modelLocations() {
        return HORIZONTAL.models();
    }

    private static ResourceLocation model(String name) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "block/world_ui/slider/" + name);
    }

    private WorldUiSliderComponents() {
    }
}
