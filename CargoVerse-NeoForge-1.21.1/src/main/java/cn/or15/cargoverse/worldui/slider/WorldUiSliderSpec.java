package cn.or15.cargoverse.worldui.slider;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** Registered slider metadata used by interaction and component-owned feedback. */
public record WorldUiSliderSpec(ResourceLocation definitionId,
                                WorldUiSliderInstance instance,
                                ResourceLocation actionId) {
    public WorldUiSliderSpec {
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(actionId, "actionId");
    }

    public double hoverOutlineThickness() {
        WorldUiSliderModelFrame frame = this.instance.component().modelFrame();
        double pixelsPerMcpx = Math.min(
            WorldUiSliderInstance.HIT_CANVAS_WIDTH
                / this.instance.component().thumbWidthMcpx(),
            WorldUiSliderInstance.HIT_CANVAS_HEIGHT
                / this.instance.component().thumbDepthMcpx());
        return frame.outlineWidthMcpx() * pixelsPerMcpx;
    }

    public double hoverOutlineOutward() {
        return this.instance.component().modelFrame()
            .highlightClearanceMcpx() / 16.0D;
    }

    public WorldUiSliderRegistry.Key registryKey() {
        return new WorldUiSliderRegistry.Key(this.definitionId,
            this.instance.sliderId());
    }
}
