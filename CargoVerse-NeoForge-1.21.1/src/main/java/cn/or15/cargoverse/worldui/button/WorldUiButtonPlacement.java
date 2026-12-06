package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** One physical placement that owns the model center, hit plane and highlight plane. */
public final class WorldUiButtonPlacement {
    private WorldUiButtonPlacement() {
    }

    static SurfaceAnchor normal(BlockPos controllerPos, String buttonId,
                                WorldUiButtonComponent component,
                                WorldUiButtonDirection direction,
                                Vec3 modelReferenceCenter,
                                Vec3 right, Vec3 down, Vec3 normal,
                                Direction interactionFace) {
        Objects.requireNonNull(direction, "direction");
        double width = direction.swapsAxes()
            ? component.worldHeight() : component.worldWidth();
        double height = direction.swapsAxes()
            ? component.worldWidth() : component.worldHeight();
        int canvasWidth = direction.swapsAxes()
            ? component.canvasHeight() : component.canvasWidth();
        int canvasHeight = direction.swapsAxes()
            ? component.canvasWidth() : component.canvasHeight();
        return anchor(controllerPos, buttonId, component.modelFrame(),
            modelReferenceCenter, right, down, normal, width, height,
            canvasWidth, canvasHeight, interactionFace);
    }

    static SurfaceAnchor large(BlockPos controllerPos, String buttonId,
                               WorldUiLargeButtonComponent component,
                               Vec3 modelReferenceCenter,
                               Vec3 right, Vec3 down, Vec3 normal,
                               Direction interactionFace) {
        return anchor(controllerPos, buttonId, component.modelFrame(),
            modelReferenceCenter, right, down, normal,
            component.worldWidth(), component.worldHeight(),
            component.canvasWidth(), component.canvasHeight(), interactionFace);
    }

    static SurfaceAnchor toggle(BlockPos controllerPos, String buttonId,
                                WorldUiToggleComponent component,
                                Vec3 modelReferenceCenter,
                                Vec3 right, Vec3 down, Vec3 normal,
                                Direction interactionFace) {
        return anchor(controllerPos, buttonId, component.modelFrame(),
            modelReferenceCenter, right, down, normal,
            component.worldWidth(), component.worldHeight(),
            component.canvasWidth(), component.canvasHeight(), interactionFace);
    }

    private static SurfaceAnchor anchor(BlockPos controllerPos, String buttonId,
                                        WorldUiButtonModelFrame frame,
                                        Vec3 modelReferenceCenter,
                                        Vec3 right, Vec3 down, Vec3 normal,
                                        double width, double height,
                                        int canvasWidth, int canvasHeight,
                                        Direction interactionFace) {
        Vec3 center = Objects.requireNonNull(modelReferenceCenter,
                "modelReferenceCenter")
            .add(normal.scale(frame.interactionOffsetMcpx() / 16.0D));
        Vec3 origin = center.subtract(right.scale(width * 0.5D))
            .subtract(down.scale(height * 0.5D));
        return new SurfaceAnchor(controllerPos, buttonId, origin,
            right, down, normal, width, height,
            canvasWidth, canvasHeight, interactionFace);
    }
}
