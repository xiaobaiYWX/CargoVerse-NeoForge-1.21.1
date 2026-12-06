package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The virtual scene owns its playback clock and never starts a server-side transfer. */
public final class AutomaticCargoPonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<AutomaticCargoPonderPlayback> LINK =
        new ElementLinkImpl<>(AutomaticCargoPonderPlayback.class);

    private final PonderScene scene;
    private float beamLength;
    private CargoDroneFlight flight = CargoDroneFlight.IDLE;

    private AutomaticCargoPonderPlayback(PonderScene scene) {
        this.scene = scene;
    }

    static void begin(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.linkElement(new AutomaticCargoPonderPlayback(ponder), LINK));
    }

    static void beam(SceneBuilder scene, float length) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> playback.beamLength = length));
    }

    static void fly(SceneBuilder scene, Vec3 target, boolean collecting) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback ->
            playback.flight = new CargoDroneFlight(ponder.getCurrentTime(), target, collecting)));
    }

    public static @Nullable AutomaticCargoPonderPlayback get(@Nullable Level level) {
        return level instanceof PonderLevel ponder && ponder.scene != null ? ponder.scene.resolve(LINK) : null;
    }

    public float beamLength() { return beamLength; }
    public CargoDroneFlight flight() { return flight; }

    public double time(float partialTick) { return scene.getCurrentTime() + partialTick; }
}
