package cn.or15.cargoverse.client.ponder;

import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import static cn.or15.cargoverse.block.CargoDockingConnectorTransform.LOCK_ANGLE;
import static cn.or15.cargoverse.block.CargoDockingConnectorTransform.LOCK_TURN_TICKS;

/** The tutorial turns the model with its own clock, without starting a physical connection. */
public final class CargoConnectionPonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<CargoConnectionPonderPlayback> LINK =
        new ElementLinkImpl<>(CargoConnectionPonderPlayback.class);

    private final PonderScene scene;
    private int turnStart;
    private float fromAngle;
    private float targetAngle;

    private CargoConnectionPonderPlayback(PonderScene scene) {
        this.scene = scene;
    }

    static void begin(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.linkElement(new CargoConnectionPonderPlayback(ponder), LINK));
    }

    static void turn(SceneBuilder scene, boolean locked) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.fromAngle = playback.angle(0);
            playback.targetAngle = locked ? LOCK_ANGLE : 0;
            playback.turnStart = ponder.getCurrentTime();
        }));
    }

    static void snapOpen(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.fromAngle = 0;
            playback.targetAngle = 0;
        }));
    }

    public static @Nullable CargoConnectionPonderPlayback get(@Nullable Level level) {
        return level instanceof PonderLevel ponder && ponder.scene != null ? ponder.scene.resolve(LINK) : null;
    }

    public float angle(float partialTick) {
        float elapsed = scene.getCurrentTime() - turnStart + partialTick;
        return Mth.clampedLerp(fromAngle, targetAngle, elapsed / LOCK_TURN_TICKS);
    }
}
