package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** Derives the moving thumb hit plane from one authored track-model origin. */
final class WorldUiSliderPlacement {
    static SurfaceAnchor place(WorldUiSliderInstance instance,
                               BlockPos controllerPos, Vec3 modelOrigin,
                               Vec3 right, Vec3 down, Vec3 normal,
                               Direction interactionFace, double value) {
        Objects.requireNonNull(instance, "instance");
        WorldUiSliderModelFrame frame = instance.component().modelFrame();
        Vec3 origin = Objects.requireNonNull(modelOrigin, "modelOrigin")
            .add(right.scale(instance.thumbStartMcpx(value) / 16.0D))
            .add(down.scale(frame.thumbDownOffsetMcpx() / 16.0D))
            .add(normal.scale(frame.thumbFaceHeightMcpx() / 16.0D));
        return new SurfaceAnchor(controllerPos, instance.sliderId(), origin,
            right, down, normal,
            instance.component().thumbWidthMcpx() / 16.0D,
            instance.component().thumbDepthMcpx() / 16.0D,
            WorldUiSliderInstance.HIT_CANVAS_WIDTH,
            WorldUiSliderInstance.HIT_CANVAS_HEIGHT, interactionFace);
    }

    private WorldUiSliderPlacement() {
    }
}
