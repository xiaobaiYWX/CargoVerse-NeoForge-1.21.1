package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Narrow runtime port required by endpoint capture. */
interface CargoRailCaptureContext {
    Map<BlockPos, CargoRailBlockEntity> interfaceSnapshot();
    void removeInvalidInterface(BlockPos pos);
    List<RailEndpoint> captureEndpoints();
    boolean isOpenCaptureEndpoint(RailEndpoint endpoint);
    RailConnection connectionAt(BlockPos interfacePos);
    RailConnection connectionForCargo(UUID cargoId);
    void indexCapturedConnection(RailConnection connection);
}
