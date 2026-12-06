package cn.or15.cargoverse.worldui;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Code-registered definition of all display surfaces owned by one controller type. */
public final class WorldUiDefinition {
    private final ResourceLocation id;
    private final List<WorldUiSurfaceDefinition> surfaces;
    private final Map<String, WorldUiSurfaceDefinition> surfacesById;

    public WorldUiDefinition(ResourceLocation id, List<WorldUiSurfaceDefinition> surfaces) {
        this.id = Objects.requireNonNull(id, "id");
        Objects.requireNonNull(surfaces, "surfaces");
        if (surfaces.isEmpty()) {
            throw new IllegalArgumentException("World UI definition requires at least one surface");
        }
        this.surfaces = List.copyOf(surfaces);
        Map<String, WorldUiSurfaceDefinition> indexed = new HashMap<>();
        for (WorldUiSurfaceDefinition surface : this.surfaces) {
            Objects.requireNonNull(surface, "surface");
            if (indexed.putIfAbsent(surface.id(), surface) != null) {
                throw new IllegalArgumentException("Duplicate World UI surface id: " + surface.id());
            }
        }
        this.surfacesById = Map.copyOf(indexed);
    }

    public ResourceLocation id() {
        return this.id;
    }

    public List<WorldUiSurfaceDefinition> surfaces() {
        return this.surfaces;
    }

    public Optional<WorldUiSurfaceDefinition> surface(String surfaceId) {
        return Optional.ofNullable(this.surfacesById.get(surfaceId));
    }
}
