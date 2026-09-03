package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoMassPlaceholderHelper;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Refreshes generated mass-placeholder blocks from the authoritative Load mass. */
public final class CargoPhysicalMassService {
    private CargoPhysicalMassService() {}

    public static RefreshResult refresh(ServerLevel level,
                                        CargoContainerInstance asset) {
        if (level == null || asset == null || asset.physical() == null) {
            return RefreshResult.complete(0.0D, 0.0D, 0.0D, 0,
                "no_physical_structure");
        }
        Optional<CargoMassPlaceholderHelper.MassAssignment> assignment =
            CargoPhysicsAdapters.current().assignMass(level, asset.physical(),
                asset.container().emptyMass(),
                asset.hasCargo() ? asset.load().cargoMass() : 0.0D);
        if (assignment.isEmpty()) {
            return RefreshResult.deferred("physical_structure_unavailable");
        }
        CargoMassPlaceholderHelper.MassAssignment value = assignment.get();
        return RefreshResult.complete(value.structuralMass(), value.containerMass(),
            value.effectiveMass(), value.placeholderCount(), "ok");
    }

    public record RefreshResult(boolean retry, double structuralMass,
                                double containerMass, double effectiveMass,
                                int placeholderCount, String reason) {
        static RefreshResult deferred(String reason) {
            return new RefreshResult(true, 0.0D, 0.0D, 0.0D, 0, reason);
        }

        static RefreshResult complete(double structuralMass, double containerMass,
                                      double effectiveMass, int placeholderCount,
                                      String reason) {
            return new RefreshResult(false, structuralMass, containerMass,
                effectiveMass, placeholderCount, reason);
        }
    }
}
