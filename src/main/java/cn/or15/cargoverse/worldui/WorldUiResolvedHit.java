package cn.or15.cargoverse.worldui;

import java.util.Objects;

/** A hit resolved against one registered definition and one interaction region. */
public record WorldUiResolvedHit(WorldUiDefinition definition,
                                 WorldUiSurfaceDefinition surface,
                                 WorldUiRegion region,
                                 SurfaceHit hit) {
    public WorldUiResolvedHit {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(hit, "hit");
    }
}
