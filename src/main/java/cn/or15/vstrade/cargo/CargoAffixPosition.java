package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;

final class CargoAffixPosition {
    private CargoAffixPosition() {
    }

    static BlockPos sample(CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (state != null) return BlockPos.containing(state.posX(), state.posY(), state.posZ());
        return cargoBox == null ? BlockPos.ZERO : cargoBox.center();
    }
}
