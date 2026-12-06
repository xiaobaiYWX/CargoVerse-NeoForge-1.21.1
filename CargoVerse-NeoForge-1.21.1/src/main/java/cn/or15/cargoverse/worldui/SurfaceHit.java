package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** Server/client-neutral result of projecting a world hit onto a logical canvas. */
public record SurfaceHit(BlockPos controllerPos, String surfaceId,
                         double normalizedX, double normalizedY,
                         double canvasX, double canvasY,
                         Vec3 worldLocation) {
    public SurfaceHit {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(surfaceId, "surfaceId");
        Objects.requireNonNull(worldLocation, "worldLocation");
    }
}
