package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Optional;

/** Immutable geometry/version snapshot supplied by a World UI controller. */
public record WorldUiTargetSnapshot(BlockPos controllerPos,
                                    ResourceLocation definitionId,
                                    long revision,
                                    List<SurfaceAnchor> surfaces) {
    public WorldUiTargetSnapshot {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(surfaces, "surfaces");
        surfaces = List.copyOf(surfaces);
        Set<String> surfaceIds = new HashSet<>();
        for (SurfaceAnchor surface : surfaces) {
            Objects.requireNonNull(surface, "surface");
            if (!surface.controllerPos().equals(controllerPos)) {
                throw new IllegalArgumentException("Surface anchor belongs to another controller");
            }
            if (!surfaceIds.add(surface.surfaceId())) {
                throw new IllegalArgumentException("Duplicate anchored surface: " + surface.surfaceId());
            }
        }
    }

    public Optional<SurfaceAnchor> surface(String id) {
        Objects.requireNonNull(id, "id");
        return this.surfaces.stream()
            .filter(surface -> id.equals(surface.surfaceId()))
            .findFirst();
    }

    public SurfaceAnchor requireSurface(String id) {
        return surface(id).orElseThrow(() -> new IllegalArgumentException(
            "Unknown anchored surface: " + id));
    }
}
