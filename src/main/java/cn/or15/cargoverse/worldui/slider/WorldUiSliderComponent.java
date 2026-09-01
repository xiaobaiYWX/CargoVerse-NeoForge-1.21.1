package cn.or15.cargoverse.worldui.slider;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Objects;

/** Reusable model and interaction geometry shared by slider instances. */
public record WorldUiSliderComponent(ResourceLocation trackModel,
                                     ResourceLocation thumbModel,
                                     double edgePaddingMcpx,
                                     double thumbWidthMcpx,
                                     double thumbDepthMcpx,
                                     double dragPixelsForFullRange,
                                     WorldUiSliderModelFrame modelFrame) {
    public WorldUiSliderComponent(ResourceLocation trackModel,
                                  ResourceLocation thumbModel,
                                  double edgePaddingMcpx,
                                  double thumbWidthMcpx,
                                  double thumbDepthMcpx,
                                  double dragPixelsForFullRange) {
        this(trackModel, thumbModel, edgePaddingMcpx, thumbWidthMcpx,
            thumbDepthMcpx, dragPixelsForFullRange,
            WorldUiSliderModelFrame.HORIZONTAL);
    }

    public WorldUiSliderComponent {
        Objects.requireNonNull(trackModel, "trackModel");
        Objects.requireNonNull(thumbModel, "thumbModel");
        requirePositive("edgePaddingMcpx", edgePaddingMcpx);
        requirePositive("thumbWidthMcpx", thumbWidthMcpx);
        requirePositive("thumbDepthMcpx", thumbDepthMcpx);
        requirePositive("dragPixelsForFullRange", dragPixelsForFullRange);
        Objects.requireNonNull(modelFrame, "modelFrame");
    }

    public WorldUiSliderInstance instance(String sliderId,
                                          double trackLengthMcpx,
                                          double minimum,
                                          double maximum,
                                          double step) {
        return new WorldUiSliderInstance(sliderId, this, trackLengthMcpx,
            minimum, maximum, step);
    }

    public List<ResourceLocation> models() {
        return List.of(this.trackModel, this.thumbModel);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }
}
