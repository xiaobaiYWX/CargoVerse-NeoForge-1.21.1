package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsSnapshotCache;
import cn.or15.vstrade.network.CargoDamageFlashPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class CargoVisualEffects {
    private static final int SMOKE_INTERVAL_TICKS = 10;
    private static final int FIRE_INTERVAL_TICKS = 5;
    private static final double DAMAGE_FLASH_RANGE_SQUARED = 96.0D * 96.0D;
    private static final long DAMAGE_FLASH_SEQUENCE_AND_COOLDOWN_TICKS = 85L;
    private static final Map<ServerLevel, Map<Long, Long>> DAMAGE_FLASH_COOLDOWNS = new WeakHashMap<>();

    private CargoVisualEffects() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            long gameTime = level.getGameTime();
            if (Math.floorMod(gameTime, FIRE_INTERVAL_TICKS) == 0L) {
                emitBurningCargoParticles(level);
            }
            if (Math.floorMod(gameTime, SMOKE_INTERVAL_TICKS) == 0L) {
                emitInvalidCargoSmoke(level);
            }
        }
    }

    private static void emitBurningCargoParticles(ServerLevel level) {
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        CargoBoxSavedData metadataData = CargoBoxSavedData.get(level);
        for (CargoRuntimeSavedData.Entry entry : runtimeData.burningEntries()) {
            CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData.get(entry.shipId());
            if (cargoBox == null) continue;
            CargoPhysicsAdapter.CargoPhysicsState state = CargoPhysicsSnapshotCache
                .get(level, entry.shipId(), cargoBox)
                .orElse(null);
            if (state == null) continue;

            double[] origin = topParticleOrigin(cargoBox, state);
            double spreadX = Math.max(0.25D, cargoBox.sizeX() * 0.18D);
            double spreadZ = Math.max(0.25D, cargoBox.sizeZ() * 0.18D);
            level.sendParticles(ParticleTypes.FLAME, origin[0], origin[1], origin[2], 10, spreadX, 0.20D, spreadZ, 0.08D);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, origin[0], origin[1] + 0.15D, origin[2], 12, spreadX, 0.30D, spreadZ, 0.06D);
            level.sendParticles(ParticleTypes.SMOKE, origin[0], origin[1] + 0.25D, origin[2], 16, spreadX, 0.40D, spreadZ, 0.08D);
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

            double[] origin = topParticleOrigin(cargoBox, state);
            level.sendParticles(
                ParticleTypes.LARGE_SMOKE,
                origin[0], origin[1], origin[2],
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
        long gameTime = level.getGameTime();
        Map<Long, Long> cooldowns = DAMAGE_FLASH_COOLDOWNS.computeIfAbsent(level, ignored -> new HashMap<>());
        if (gameTime < cooldowns.getOrDefault(shipId, 0L)) {
            return;
        }
        cooldowns.put(shipId, gameTime + DAMAGE_FLASH_SEQUENCE_AND_COOLDOWN_TICKS);
        if (cooldowns.size() > 256) {
            cooldowns.entrySet().removeIf(entry -> gameTime >= entry.getValue());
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

    private static double[] topParticleOrigin(CargoBoxSavedData.CargoBoxEntry cargoBox,
                                              CargoPhysicsAdapter.CargoPhysicsState state) {
        double topOffset = Math.max(0.5D, cargoBox.sizeY() * 0.5D) + 0.1D;
        double[] topNormal = rotatedUp(state);
        return new double[]{
            state.posX() + topNormal[0] * topOffset,
            state.posY() + topNormal[1] * topOffset,
            state.posZ() + topNormal[2] * topOffset
        };
    }
}
