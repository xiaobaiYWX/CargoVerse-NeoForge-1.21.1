package cn.or15.cargoverse.ship;

import net.minecraft.core.BlockPos;

/** Outcome of placing and registering a new container asset. */
public record CargoContainerSpawnResult(
    boolean success,
    String message,
    String containerDefinitionId,
    String templateId,
    BlockPos origin,
    long containerId,
    int blockCount,
    String displayName,
    String sizeClass,
    double mass
) {
    public static CargoContainerSpawnResult failure(String message) {
        return new CargoContainerSpawnResult(false, message, "", "", BlockPos.ZERO, -1L, 0, "", "", 0.0D);
    }

    public static CargoContainerSpawnResult success(String definitionId, String templateId, BlockPos origin,
                                                     long containerId, int blockCount, String displayName,
                                                     String sizeClass, double mass) {
        return new CargoContainerSpawnResult(true, "ok", definitionId, templateId, origin.immutable(),
            containerId, blockCount, displayName, sizeClass, Math.max(0.0D, mass));
    }
}
