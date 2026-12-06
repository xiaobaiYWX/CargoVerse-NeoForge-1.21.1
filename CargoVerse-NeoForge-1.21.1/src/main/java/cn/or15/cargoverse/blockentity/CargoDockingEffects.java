package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModParticles;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3d;

/** Projects twistlock effects from the connector's contact to world space. */
final class CargoDockingEffects {
    private CargoDockingEffects() {}

    static void lockStarted(CargoDockingPortBlockEntity port) {
        emit(port, true);
    }

    static void tornOff(CargoDockingPortBlockEntity port) {
        emit(port, false);
    }

    private static void emit(CargoDockingPortBlockEntity port, boolean lockStarting) {
        var level = port.getLevel();
        if (level instanceof PonderLevel) return; // The scene emits particles at its animated joint positions.
        var contact = port.getDockingSurfacePosition();
        var facing = port.getFacing();
        var structure = port.getLatestSubLevel();
        var origin = new Vector3d(contact.x, contact.y, contact.z);
        var axis = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        if (structure != null) {
            var pose = structure.logicalPose();
            pose.transformPosition(origin, origin);
            pose.orientation().transform(axis);
        }
        level.addParticle(ModParticles.SPARKS_OUTBREAK.get(), origin.x, origin.y, origin.z, axis.x, axis.y, axis.z);
        if (lockStarting) {
            level.playLocalSound(origin.x, origin.y, origin.z,
                SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 1, 1, false);
        }
    }
}
