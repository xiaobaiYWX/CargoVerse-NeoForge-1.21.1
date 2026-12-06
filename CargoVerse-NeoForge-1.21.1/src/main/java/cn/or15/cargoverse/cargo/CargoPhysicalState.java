package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;

/** Physical assembly metadata. Cargo type and cargo affixes deliberately do not belong here. */
public record CargoPhysicalState(
    String dimensionId,
    String physicsProvider,
    String physicsId,
    int physicsRuntimeId,
    String templateId,
    BlockPos origin,
    int sizeX,
    int sizeY,
    int sizeZ,
    int blockCount,
    CargoPhysicalLayout layout
) {
    public CargoPhysicalState(String dimensionId,String physicsProvider,String physicsId,int physicsRuntimeId,String templateId,
        BlockPos origin,int sizeX,int sizeY,int sizeZ,int blockCount) {
        this(dimensionId,physicsProvider,physicsId,physicsRuntimeId,templateId,origin,sizeX,sizeY,sizeZ,blockCount,CargoPhysicalLayout.UNRECORDED);
    }
    public CargoPhysicalState {
        dimensionId = safe(dimensionId);
        physicsProvider = safe(physicsProvider);
        physicsId = safe(physicsId);
        templateId = safe(templateId);
        origin = origin == null ? BlockPos.ZERO : origin.immutable();
        sizeX = Math.max(0, sizeX);
        sizeY = Math.max(0, sizeY);
        sizeZ = Math.max(0, sizeZ);
        blockCount = Math.max(0, blockCount);
        layout=layout==null?CargoPhysicalLayout.UNRECORDED:layout;
        layout.validateBounds(sizeX,sizeY,sizeZ);
    }

    public BlockPos center() {
        return origin.offset(Math.max(0, sizeX - 1) / 2, Math.max(0, sizeY - 1) / 2,
            Math.max(0, sizeZ - 1) / 2);
    }

    public CargoPhysicalState withPhysics(String provider, String id, int runtimeId) {
        return new CargoPhysicalState(dimensionId, provider, id, runtimeId, templateId, origin,
            sizeX, sizeY, sizeZ, blockCount,layout);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
