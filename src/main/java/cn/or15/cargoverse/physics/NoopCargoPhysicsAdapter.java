package cn.or15.cargoverse.physics;

import cn.or15.cargoverse.cargo.CargoBoxSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

final class NoopCargoPhysicsAdapter implements CargoPhysicsAdapter {
    static final NoopCargoPhysicsAdapter INSTANCE = new NoopCargoPhysicsAdapter();

    private NoopCargoPhysicsAdapter() {
    }

    @Override
    public AssemblyResult assembleCargoBox(ServerLevel level,
                                           long cargoBoxId,
                                           CargoBoxSavedData.CargoBoxEntry entry,
                                           List<BlockPos> blockPositions) {
        return AssemblyResult.skipped("No cargo physics adapter is available");
    }

    @Override
    public boolean removeCargoBox(ServerLevel level, long cargoBoxId, CargoBoxSavedData.CargoBoxEntry entry) {
        return false;
    }
}
