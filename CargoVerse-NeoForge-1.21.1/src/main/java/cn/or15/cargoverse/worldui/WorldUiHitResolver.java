package cn.or15.cargoverse.worldui;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;
import java.util.Optional;

/** Deterministic hit resolver used identically for client feedback and server actions. */
public final class WorldUiHitResolver {
    public static Optional<WorldUiResolvedHit> resolve(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        BlockHitResult blockHit, double planeTolerance) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(blockHit, "blockHit");
        Optional<WorldUiDefinition> definitionResult = definitions.get(target.definitionId());
        if (definitionResult.isEmpty()) return Optional.empty();
        WorldUiDefinition definition = definitionResult.get();
        for (SurfaceAnchor anchor : target.surfaces()) {
            Optional<WorldUiSurfaceDefinition> surfaceResult = definition.surface(anchor.surfaceId());
            if (surfaceResult.isEmpty()) continue;
            WorldUiSurfaceDefinition surface = surfaceResult.get();
            if (surface.canvasWidth() != anchor.canvasWidth()
                || surface.canvasHeight() != anchor.canvasHeight()) continue;
            Optional<SurfaceHit> hitResult = SurfaceTransform.hit(anchor,
                blockHit.getLocation(), blockHit.getDirection(), planeTolerance);
            if (hitResult.isEmpty()) continue;
            SurfaceHit hit = hitResult.get();
            Optional<WorldUiRegion> region = surface.hit(hit.canvasX(), hit.canvasY());
            if (region.isPresent()) {
                return Optional.of(new WorldUiResolvedHit(definition, surface,
                    region.get(), hit));
            }
        }
        return Optional.empty();
    }

    /** Resolves the nearest actionable surface hit from a server-owned eye ray. */
    public static Optional<WorldUiResolvedHit> resolveRay(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        Vec3 rayOrigin, Vec3 rayDirection, double maxDistance) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(rayOrigin, "rayOrigin");
        Objects.requireNonNull(rayDirection, "rayDirection");
        Optional<WorldUiDefinition> definitionResult = definitions.get(target.definitionId());
        if (definitionResult.isEmpty()) return Optional.empty();
        WorldUiDefinition definition = definitionResult.get();
        WorldUiResolvedHit nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (SurfaceAnchor anchor : target.surfaces()) {
            Optional<WorldUiSurfaceDefinition> surfaceResult = definition.surface(anchor.surfaceId());
            if (surfaceResult.isEmpty()) continue;
            WorldUiSurfaceDefinition surface = surfaceResult.get();
            if (surface.canvasWidth() != anchor.canvasWidth()
                || surface.canvasHeight() != anchor.canvasHeight()) continue;
            Optional<SurfaceHit> hitResult = SurfaceTransform.rayHit(anchor,
                rayOrigin, rayDirection, maxDistance);
            if (hitResult.isEmpty()) continue;
            SurfaceHit hit = hitResult.get();
            Optional<WorldUiRegion> region = surface.hit(hit.canvasX(), hit.canvasY());
            if (region.isEmpty()) continue;
            double distance = rayOrigin.distanceToSqr(hit.worldLocation());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = new WorldUiResolvedHit(definition, surface, region.get(), hit);
            }
        }
        return Optional.ofNullable(nearest);
    }

    private WorldUiHitResolver() {
    }
}
