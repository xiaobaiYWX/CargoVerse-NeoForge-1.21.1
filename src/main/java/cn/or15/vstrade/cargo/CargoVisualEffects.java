package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsSnapshotCache;
import cn.or15.vstrade.network.CargoDamageFlashPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CargoVisualEffects {
    private static final int SMOKE_INTERVAL_TICKS = 10;
    private static final double DAMAGE_FLASH_RANGE_SQUARED = 96.0D * 96.0D;

    private CargoVisualEffects() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (Math.floorMod(level.getGameTime(), SMOKE_INTERVAL_TICKS) != 0L) {
                continue;
            }
            emitInvalidCargoSmoke(level);
        }
    }

    private static void emitInvalidCargoSmoke(ServerLevel level) {
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        CargoBoxSavedData metadataData = CargoBoxSavedData.get(level);
        for (CargoRuntimeSavedData.Entry entry : runtimeData.invalidEntries()) {
            CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData.get(entry.shipId());
            if (cargoBox == null) {
                continue;
            }
            CargoPhysicsAdapter.CargoPhysicsState state = CargoPhysicsSnapshotCache
                .get(level, entry.shipId(), cargoBox)
                .orElse(null);
            if (state == null) {
                continue;
            }

            double topOffset = Math.max(0.5D, cargoBox.sizeY() * 0.5D) + 0.1D;
            double[] topNormal = rotatedUp(state);
            double particleX = state.posX() + topNormal[0] * topOffset;
            double particleY = state.posY() + topNormal[1] * topOffset;
            double particleZ = state.posZ() + topNormal[2] * topOffset;
            level.sendParticles(
                ParticleTypes.LARGE_SMOKE,
                particleX, particleY, particleZ,
                2,
                Math.max(0.15D, cargoBox.sizeX() * 0.08D),
                0.15D,
                Math.max(0.15D, cargoBox.sizeZ() * 0.08D),
                0.015D
            );
        }
    }

    public static void flashDamage(ServerLevel level,
                                   long shipId,
                                   CargoBoxSavedData.CargoBoxEntry cargoBox,
                                   CargoPhysicsAdapter.CargoPhysicsState state) {
        if (level == null || cargoBox == null || state == null) {
            return;
        }
        CargoDamageFlashPacket packet = new CargoDamageFlashPacket(
            shipId,
            cargoBox.physicsId()
        );
        for (var player : level.players()) {
            if (player.distanceToSqr(state.posX(), state.posY(), state.posZ()) <= DAMAGE_FLASH_RANGE_SQUARED) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    private static double[] rotatedUp(CargoPhysicsAdapter.CargoPhysicsState state) {
        double x = state.rotX();
        double y = state.rotY();
        double z = state.rotZ();
        double w = state.rotW();
        double lengthSquared = x * x + y * y + z * z + w * w;
        if (lengthSquared <= 1.0E-12D) {
            return new double[]{0.0D, 1.0D, 0.0D};
        }
        double inverseLength = 1.0D / Math.sqrt(lengthSquared);
        x *= inverseLength;
        y *= inverseLength;
        z *= inverseLength;
        w *= inverseLength;
        return new double[]{
            2.0D * (x * y - w * z),
            1.0D - 2.0D * (x * x + z * z),
            2.0D * (y * z + w * x)
        };
    }
}
