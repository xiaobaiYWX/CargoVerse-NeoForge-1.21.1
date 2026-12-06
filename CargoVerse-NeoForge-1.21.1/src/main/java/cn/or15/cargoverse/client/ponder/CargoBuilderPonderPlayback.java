package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.client.renderer.CargoBuilderPonderFlight;
import cn.or15.cargoverse.worldui.button.WorldUiButtonPressCurve;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The storyboard drives the controls and flight on Ponder's clock. */
public final class CargoBuilderPonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<CargoBuilderPonderPlayback> LINK =
        new ElementLinkImpl<>(CargoBuilderPonderPlayback.class);

    private final PonderScene scene;
    private final CargoBuilderPonderFlight flight;
    private final int duration;
    private int buildStart = -1;
    private int pressStart;
    private WorldUiLargeButtonInstance pressed;

    private CargoBuilderPonderPlayback(PonderScene scene, BlockPos builder, Direction facing,
                                       BlockPos output, Vec3i size, int duration) {
        this.scene = scene;
        this.flight = new CargoBuilderPonderFlight(builder, facing, output, size, duration);
        this.duration = duration;
    }

    static void begin(SceneBuilder scene, BlockPos builder, Direction facing, BlockPos output, Vec3i size, int duration) {
        scene.addInstruction(ponder -> {
            var playback = new CargoBuilderPonderPlayback(ponder, builder, facing, output, size, duration);
            ponder.linkElement(playback, LINK);
            ponder.addElement(playback);
        });
    }

    static void press(SceneBuilder scene, WorldUiLargeButtonInstance button) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.pressed = button;
            playback.pressStart = ponder.getCurrentTime();
        }));
    }

    static void startBuild(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> playback.buildStart = ponder.getCurrentTime()));
    }

    public static @Nullable CargoBuilderPonderPlayback get(@Nullable Level level) {
        return level instanceof PonderLevel ponder && ponder.scene != null ? ponder.scene.resolve(LINK) : null;
    }

    public CargoBuilderPonderFlight flight() { return flight; }

    public double buildElapsed(float partial) {
        return buildStart < 0 ? -1 : scene.getCurrentTime() + partial - buildStart;
    }

    public int builtLayers(int height, float partial) {
        return (int) (height * Math.clamp(buildElapsed(partial) / duration, 0, 1));
    }

    public float buttonProgress(WorldUiLargeButtonInstance button, float partial) {
        return pressed == button
            ? (float) WorldUiButtonPressCurve.progress((scene.getCurrentTime() + partial - pressStart) / 20,
                button.component().animation())
            : 0;
    }

    @Override
    public void tick(PonderScene scene) {
        // Ponder ticks elements before advancing its clock for the next rendered frame.
        if (buildStart >= 0) flight.emitEffects(scene.getWorld(), scene.getCurrentTime() + 1 - buildStart);
    }
}
