package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class KeepUprightAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.PHYSICS;
    }

    @Override
    public void tick(ServerLevel level,
                     CargoPhysicalState cargoBox,
                     CargoContainerInstance container,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState,
                     int elapsedTicks) {
        double upDot = physicsState == null ? 1.0D : upDot(physicsState);
        double minUpDot = Math.max(-1.0D, Math.min(1.0D, definition.paramAsDouble("min_up_dot", 0.5D)));
        boolean tipped = upDot < minUpDot;

        if (tipped) {

            runtime.applyLoss(definition, elapsedTicks);
        }
    }

    private static double upDot(CargoPhysicsAdapter.CargoPhysicsState state) {
        double x = state.rotX();
        double y = state.rotY();
        double z = state.rotZ();
        double w = state.rotW();
        double length = Math.sqrt(x * x + y * y + z * z + w * w);
        if (length <= 1.0E-6D) {
            return 1.0D;
        }
        x /= length;
        z /= length;
        return Math.max(-1.0D, Math.min(1.0D, 1.0D - 2.0D * (x * x + z * z)));
    }
}
