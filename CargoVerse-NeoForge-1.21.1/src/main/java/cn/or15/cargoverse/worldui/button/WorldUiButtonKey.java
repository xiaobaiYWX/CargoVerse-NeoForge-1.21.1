package cn.or15.cargoverse.worldui.button;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** Identifies one placed button animation without conflating dimensions. */
public record WorldUiButtonKey(ResourceLocation dimensionId,
                               ResourceLocation definitionId,
                               BlockPos controllerPos,
                               String surfaceId,
                               String elementId) {
    public WorldUiButtonKey {
        Objects.requireNonNull(dimensionId, "dimensionId");
        Objects.requireNonNull(definitionId, "definitionId");
        controllerPos = Objects.requireNonNull(controllerPos,
            "controllerPos").immutable();
        surfaceId = Objects.requireNonNull(surfaceId, "surfaceId");
        elementId = Objects.requireNonNull(elementId, "elementId");
    }

    public WorldUiButtonRegistry.Key registryKey() {
        return new WorldUiButtonRegistry.Key(
            this.definitionId, this.surfaceId, this.elementId);
    }
}
