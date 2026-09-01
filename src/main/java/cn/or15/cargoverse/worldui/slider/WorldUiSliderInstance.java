package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** One configured slider: track length, numeric range and quantization step. */
public record WorldUiSliderInstance(String sliderId,
                                    WorldUiSliderComponent component,
                                    double trackLengthMcpx,
                                    double minimum,
                                    double maximum,
                                    double step) {
    public static final int HIT_CANVAS_WIDTH = 16;
    public static final int HIT_CANVAS_HEIGHT = 40;

    public WorldUiSliderInstance {
        if (Objects.requireNonNull(sliderId, "sliderId").isBlank()) {
            throw new IllegalArgumentException("sliderId must not be blank");
        }
        Objects.requireNonNull(component, "component");
        if (!Double.isFinite(trackLengthMcpx)
            || trackLengthMcpx < component.edgePaddingMcpx() * 2.0D
                + component.thumbWidthMcpx()
            || trackLengthMcpx > 256.0D) {
            throw new IllegalArgumentException("invalid slider track length");
        }
        if (!Double.isFinite(minimum) || !Double.isFinite(maximum)
            || maximum <= minimum) {
            throw new IllegalArgumentException("slider maximum must exceed minimum");
        }
        if (!Double.isFinite(step) || step <= 0.0D
            || step > maximum - minimum) {
            throw new IllegalArgumentException("invalid slider step");
        }
        double stepCount = (maximum - minimum) / step;
        if (Math.abs(stepCount - Math.rint(stepCount)) > 1.0E-7D) {
            throw new IllegalArgumentException(
                "slider range must contain a whole number of steps");
        }
    }

    public <C extends cn.or15.cargoverse.worldui.WorldUiController>
        WorldUiSliderSet.Builder<C> install(
            WorldUiSliderSet.Builder<C> builder, ResourceLocation actionId,
            WorldUiSliderSet.ValueGetter<C> getter,
            WorldUiSliderSet.ValueSetter<C> setter) {
        return builder.slider(this, actionId, getter, setter);
    }

    public double normalize(double value) {
        return clamp01((quantize(value) - this.minimum)
            / (this.maximum - this.minimum));
    }

    public double valueAt(double normalized) {
        return quantize(this.minimum + clamp01(normalized)
            * (this.maximum - this.minimum));
    }

    public double quantize(double value) {
        double clamped = Math.max(this.minimum, Math.min(this.maximum, value));
        double steps = Math.rint((clamped - this.minimum) / this.step);
        return Math.max(this.minimum,
            Math.min(this.maximum, this.minimum + steps * this.step));
    }

    public double thumbStartMcpx(double value) {
        double travel = this.trackLengthMcpx
            - this.component.edgePaddingMcpx() * 2.0D
            - this.component.thumbWidthMcpx();
        return this.component.edgePaddingMcpx() + travel * normalize(value);
    }

    public String formatValue(double value) {
        int scale = Math.min(4, Math.max(0,
            BigDecimal.valueOf(this.step).stripTrailingZeros().scale()));
        return BigDecimal.valueOf(quantize(value)).setScale(scale,
            RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** Hit plane follows the moving thumb; the rest of the track is not clickable. */
    public SurfaceAnchor anchor(BlockPos controllerPos, Vec3 trackOrigin,
                                Vec3 right, Vec3 down, Vec3 normal,
                                Direction interactionFace, double value) {
        Vec3 origin = trackOrigin
            .add(right.scale(thumbStartMcpx(value) / 16.0D))
            .add(down.scale(0.5D / 16.0D));
        return new SurfaceAnchor(controllerPos, this.sliderId, origin,
            right, down, normal, this.component.thumbWidthMcpx() / 16.0D,
            this.component.thumbDepthMcpx() / 16.0D,
            HIT_CANVAS_WIDTH, HIT_CANVAS_HEIGHT, interactionFace);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        return Math.max(0.0D, Math.min(1.0D, value));
    }
}
