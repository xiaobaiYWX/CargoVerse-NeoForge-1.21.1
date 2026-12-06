package cn.or15.cargoverse.worldui.control;

import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.List;

/** Single client model-registration entry for every packaged physical control. */
public final class WorldUiControlComponents {
    public static List<ResourceLocation> modelLocations() {
        LinkedHashSet<ResourceLocation> models = new LinkedHashSet<>();
        models.addAll(WorldUiButtonComponents.modelLocations());
        models.addAll(WorldUiSliderComponents.modelLocations());
        return List.copyOf(models);
    }

    private WorldUiControlComponents() {
    }
}
