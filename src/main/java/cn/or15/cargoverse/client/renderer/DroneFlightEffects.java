package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.client.effect.particle.DirectionalAirflowParticle;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.lang.ref.WeakReference;

/** Client-tick effects for one running drone, using the same position as its model. */
final class DroneFlightEffects {
    private static final Vec3 DOWN = new Vec3(0, -1, 0);
    private static final double RANGE_SQUARED = 32 * 32;
    private BeeLoop sound;
    private int airflowRemainder;

    void tick(Minecraft minecraft, ClientLevel level, BlockEntity owner, Vec3 origin,
              double rotorHeight, float strength, int drone) {
        if (origin == null || strength <= 0.03F) {
            stop(minecraft);
            return;
        }
        var structure = Sable.HELPER.getContaining(level, owner.getBlockPos());
        Vec3 down = DOWN;
        if (structure != null) {
            var pose = structure.logicalPose();
            var position = pose.transformPosition(new Vector3d(origin.x, origin.y, origin.z));
            var axis = pose.orientation().transform(new Vector3d(0, -1, 0));
            origin = new Vec3(position.x, position.y, position.z);
            down = new Vec3(axis.x, axis.y, axis.z);
        }
        if (minecraft.gameRenderer.getMainCamera().getPosition().distanceToSqr(origin) > RANGE_SQUARED) {
            stop(minecraft);
            return;
        }

        // Eight particles per second per drone, at twenty client ticks per second.
        airflowRemainder += 8;
        if (airflowRemainder >= 20) {
            airflowRemainder -= 20;
            DirectionalAirflowParticle.emit(level, origin.subtract(down.scale(rotorHeight)), down);
        }
        boolean startSound = sound == null || sound.isStopped();
        if (startSound) sound = new BeeLoop(owner, drone);
        sound.update(origin, strength, level.getGameTime());
        if (startSound) minecraft.getSoundManager().play(sound);
    }

    void stop(Minecraft minecraft) {
        airflowRemainder = 0;
        if (sound != null) {
            sound.finish();
            minecraft.getSoundManager().stop(sound);
            sound = null;
        }
    }

    private static final class BeeLoop extends AbstractTickableSoundInstance {
        private final WeakReference<BlockEntity> owner;
        private long updatedTick;

        BeeLoop(BlockEntity owner, int drone) {
            super(SoundEvents.BEE_LOOP, SoundSource.BLOCKS, RandomSource.create());
            this.owner = new WeakReference<>(owner);
            looping = true;
            pitch = 1.0F + drone * 0.06F;
        }

        void update(Vec3 position, float strength, long tick) {
            x = position.x;
            y = position.y;
            z = position.z;
            volume = 0.18F * strength;
            updatedTick = tick;
        }

        void finish() { stop(); }

        @Override public void tick() {
            var source = owner.get();
            var level = Minecraft.getInstance().level;
            if (source == null || source.isRemoved() || level == null || source.getLevel() != level
                    || level.getGameTime() - updatedTick > 4) stop();
        }
    }
}
