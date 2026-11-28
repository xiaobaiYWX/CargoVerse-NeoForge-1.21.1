package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.worldui.button.WorldUiButtonAnimationSpec;
import cn.or15.cargoverse.worldui.button.WorldUiButtonPressCurve;
import java.util.HashMap;
import java.util.Map;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Player-trade visuals run on the scene clock, including when the viewer pauses or seeks. */
public final class PlayerTradePonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<PlayerTradePonderPlayback> LINK =
        new ElementLinkImpl<>(PlayerTradePonderPlayback.class);

    private final PonderScene scene;
    private final Map<Control, Integer> presses = new HashMap<>();
    private BlockPos flyingTerminal;
    private CargoDroneFlight flight = CargoDroneFlight.IDLE;
    private int beaconBroadcastStart;

    private PlayerTradePonderPlayback(PonderScene scene) {
        this.scene = scene;
    }

    static void begin(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.linkElement(new PlayerTradePonderPlayback(ponder), LINK));
    }

    static void press(SceneBuilder scene, BlockPos pos, String button) {
        var control = new Control(pos, button);
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback ->
            playback.presses.put(control, ponder.getCurrentTime())));
    }

    static void deliver(SceneBuilder scene, BlockPos terminal, Vec3 target) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.flyingTerminal = terminal;
            playback.flight = new CargoDroneFlight(ponder.getCurrentTime(), target, false);
        }));
    }

    static void startBeaconBroadcast(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback ->
            playback.beaconBroadcastStart = ponder.getCurrentTime()));
    }

    public static @Nullable PlayerTradePonderPlayback get(@Nullable Level level) {
        return level instanceof PonderLevel ponder && ponder.scene != null ? ponder.scene.resolve(LINK) : null;
    }

    public double time(float partialTick) { return scene.getCurrentTime() + partialTick; }

    public int beaconBroadcastTicks() { return scene.getCurrentTime() - beaconBroadcastStart; }

    public CargoDroneFlight flight(BlockPos pos) {
        return pos.equals(flyingTerminal) ? flight : CargoDroneFlight.IDLE;
    }

    public float progress(BlockPos pos, String button, WorldUiButtonAnimationSpec animation, float partialTick) {
        Integer start = presses.get(new Control(pos, button));
        return start == null ? 0 : (float) WorldUiButtonPressCurve.progress((time(partialTick) - start) / 20, animation);
    }

    private record Control(BlockPos pos, String button) {}
}
