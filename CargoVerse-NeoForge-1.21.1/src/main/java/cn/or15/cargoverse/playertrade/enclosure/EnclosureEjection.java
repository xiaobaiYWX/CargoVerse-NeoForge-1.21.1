package cn.or15.cargoverse.playertrade.enclosure;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Only committed releases enter this short-lived launch queue. No entity flags or save data are changed while waiting. */
public final class EnclosureEjection {
    private static final double FORWARD_SPEED = 0.22;
    private static final double UP_SPEED = 0.28;
    private static final Map<Mob, Launch> WAITING = new WeakHashMap<>();

    private EnclosureEjection() {}

    public static void begin(ServerLevel level, EnclosureCoreBlockEntity core, List<Mob> mobs) {
        long releaseTick = core.startReleaseAnimation(mobs);
        var rear = core.getBlockState().getValue(EnclosureCoreBlock.FACING).getOpposite();
        var outward = Vec3.atLowerCornerOf(rear.getNormal());
        var launch = new Launch(releaseTick, outward, core.getBlockPos().relative(rear, 2));
        for (var mob : mobs) {
            if (releaseTick <= level.getGameTime()) launch.eject(level, mob);
            else WAITING.put(mob, launch);
        }
    }

    public static boolean waiting(Mob mob) {
        return !WAITING.isEmpty() && WAITING.containsKey(mob);
    }

    public static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        var entries = WAITING.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var mob = entry.getKey();
            var launch = entry.getValue();
            if (mob == null || !mob.isAlive() || mob.isRemoved()) {
                entries.remove();
            } else if (mob.level() instanceof ServerLevel level && level.getServer() == server
                && level.getGameTime() >= launch.tick) {
                launch.eject(level, mob);
                entries.remove();
            }
        }
    }

    private static final class Launch {
        final long tick;
        private final Vec3 outward;
        private final BlockPos soundPos;
        private boolean playedPickup;

        Launch(long tick, Vec3 outward, BlockPos soundPos) {
            this.tick = tick;
            this.outward = outward;
            this.soundPos = soundPos;
        }

        void eject(ServerLevel level, Mob mob) {
            mob.setDeltaMovement(outward.scale(FORWARD_SPEED).add(0, UP_SPEED, 0));
            mob.hasImpulse = true;
            mob.hurtMarked = true;
            if (!playedPickup) {
                level.playSound(null, soundPos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.55F, 1.25F);
                playedPickup = true;
            }
            for (int i = 0; i < 4; i++) {
                double spread = (i - 1.5) * 0.12;
                // A zero count sends one cloud with explicit velocity along the launch direction.
                level.sendParticles(ParticleTypes.CLOUD,
                    mob.getX() + outward.z * spread, mob.getY() + 0.22 + i * 0.03, mob.getZ() - outward.x * spread,
                    0, outward.x * 0.16 + outward.z * spread * 0.25, 0.085, outward.z * 0.16 - outward.x * spread * 0.25, 1);
            }
        }
    }
}
