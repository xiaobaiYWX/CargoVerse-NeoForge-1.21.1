package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;

/** One positional bee loop per visible drone; sound ticks also clean up unrendered machines. */
final class CargoBuilderDroneSound extends AbstractTickableSoundInstance {
    private final WeakReference<CargoBuilderBlockEntity> owner;
    private final long job;
    private long updated;

    CargoBuilderDroneSound(
            CargoBuilderBlockEntity builder, Vec3 position, float strength, int drone) {
        super(SoundEvents.BEE_LOOP, SoundSource.BLOCKS, RandomSource.create());
        owner = new WeakReference<>(builder);
        job = builder.visualJobId();
        looping = true;
        delay = 0;
        pitch = 1.0F + drone * 0.06F;
        update(position, strength);
    }

    void update(Vec3 position, float strength) {
        x = position.x;
        y = position.y;
        z = position.z;
        volume = 0.18F * strength;
        var builder = owner.get();
        if (builder != null && builder.getLevel() != null)
            updated = builder.getLevel().getGameTime();
    }

    void finish() {
        stop();
        Minecraft.getInstance().getSoundManager().stop(this);
    }

    @Override
    public void tick() {
        var builder = owner.get();
        var client = Minecraft.getInstance();
        if (builder == null
                || builder.isRemoved()
                || builder.getLevel() != client.level
                || client.level == null) {
            stop();
            return;
        }
        // Keeping a running job audible does not depend on whether its model is in the view
        // frustum.
        if (client.gameRenderer.getMainCamera().getPosition().distanceToSqr(new Vec3(x, y, z))
                        > 48 * 48
                || builder.busy() && builder.visualJobId() != job
                || !builder.busy() && client.level.getGameTime() - updated > 3) stop();
    }
}
