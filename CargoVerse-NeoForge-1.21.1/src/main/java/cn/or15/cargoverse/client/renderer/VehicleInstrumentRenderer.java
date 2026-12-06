package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.VehicleInstrumentBaseBlock;
import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import cn.or15.cargoverse.client.gui.instrument.AttitudeIndicator;
import cn.or15.cargoverse.client.gui.instrument.ClampedDialMeter;
import cn.or15.cargoverse.client.gui.instrument.Compass;
import cn.or15.cargoverse.client.gui.instrument.DialMeter;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.Speedometer;
import cn.or15.cargoverse.client.gui.instrument.TrackDeviationIndicator;
import cn.or15.cargoverse.client.gui.instrument.VerticalSpeedIndicator;
import cn.or15.cargoverse.client.ponder.VehicleInstrumentPonderPlayback;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.client.worldui.vehicle.VehicleInstrumentViewState;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import cn.or15.cargoverse.worldui.vehicle.VehicleInstrumentWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** The housing obtains physical readings; the reusable instrument components remain render-only. */
public final class VehicleInstrumentRenderer implements BlockEntityRenderer<VehicleInstrumentBlockEntity> {
    // A data reference, independent of the housing's slope: local +Z is the bow, -X is right.
    private static final Vec3 LOCAL_VEHICLE_RIGHT = new Vec3(-1, 0, 0);
    private static final Compass COMPASS = new Compass();
    private static final AttitudeIndicator ATTITUDE = new AttitudeIndicator();
    private static final InstrumentStateCache<List<AttitudeIndicator.RenderState>> ATTITUDE_MESHES =
        new InstrumentStateCache<>(ignored -> IntStream.range(0, VehicleInstrumentModules.MAX_SIZE)
            .mapToObj(slot -> ATTITUDE.createRenderState()).toList());
    private static final VerticalSpeedIndicator VERTICAL_SPEED = new VerticalSpeedIndicator();
    private static final TrackDeviationIndicator TRACK = new TrackDeviationIndicator();
    private static final DialMeter ALTIMETER = new DialMeter(InstrumentInfo.localized("vehicle_altimeter"));
    private static final Map<Speedometer.Unit, Speedometer> SPEEDOMETERS = Map.of(
        Speedometer.Unit.METERS_PER_SECOND, new Speedometer(Speedometer.Unit.METERS_PER_SECOND),
        Speedometer.Unit.KILOMETERS_PER_HOUR, new Speedometer(Speedometer.Unit.KILOMETERS_PER_HOUR),
        Speedometer.Unit.KNOTS, new Speedometer(Speedometer.Unit.KNOTS));
    private static final ClampedDialMeter AIR_PRESSURE = new ClampedDialMeter(InstrumentInfo.localized("vehicle_air_pressure"));
    private static final InstrumentStateCache<List<DialAnimations>> DIAL_ANIMATIONS =
        new InstrumentStateCache<>(ignored -> IntStream.range(0, VehicleInstrumentModules.MAX_SIZE)
            .mapToObj(slot -> new DialAnimations()).toList());
    private final Font font;

    public VehicleInstrumentRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    private record DialAnimations(VerticalSpeedIndicator.AnimationState verticalSpeed,
                                  DialMeter.AnimationState altitude, Speedometer.AnimationState speed,
                                  ClampedDialMeter.AnimationState pressure) {
        private DialAnimations() {
            this(VERTICAL_SPEED.createAnimationState(), ALTIMETER.createAnimationState(),
                SPEEDOMETERS.get(Speedometer.Unit.METERS_PER_SECOND).createAnimationState(), AIR_PRESSURE.createAnimationState());
        }
    }

    @Override
    public void render(VehicleInstrumentBlockEntity instrument, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int packedLight, int overlay) {
        if (!instrument.isWorldUiStructureValid()) return;
        Level level = instrument.getLevel();
        int light = level == null ? packedLight : LevelRenderer.getLightColor(level, instrument.getBlockPos().above());
        WorldUiWorldRenderer.render(instrument.worldUiTargetSnapshot(), sample(instrument, partialTick), partialTick,
            poses, buffers, this.font, Vec3.atLowerCornerOf(instrument.getBlockPos()), light, overlay);
    }

    private static WorldUiViewState sample(VehicleInstrumentBlockEntity instrument, float partialTick) {
        var modules = instrument.modules();
        if (modules.isEmpty()) return new VehicleInstrumentViewState.PanelReading(List.of());
        var ponder = VehicleInstrumentPonderPlayback.get(instrument.getLevel());
        if (ponder != null) {
            var readings = ponder.readings(instrument.getBlockPos(), partialTick);
            return samplePanel(instrument, modules, readings.orientation(), readings.velocity(),
                readings.pressurePercent(), readings.altitude());
        }
        var containing = instrument.getLevel() == null ? null : Sable.HELPER.getContaining(instrument);
        ClientSubLevel vehicle = containing instanceof ClientSubLevel candidate && !candidate.isRemoved() ? candidate : null;
        boolean needsOrientation = modules.contains(VehicleInstrumentType.COMPASS) || modules.contains(VehicleInstrumentType.ATTITUDE)
            || modules.contains(VehicleInstrumentType.TRACK_DEVIATION);
        var pose = vehicle == null || !needsOrientation ? null : vehicle.renderPose(partialTick);
        return samplePanel(instrument, modules, pose == null ? null : pose.orientation(),
            vehicle == null ? VehicleInstrumentMotion.UNAVAILABLE : instrument.linearVelocity(),
            instrument.airPressurePercent(), instrument.altitudeMeters());
    }

    private static VehicleInstrumentViewState.PanelReading samplePanel(VehicleInstrumentBlockEntity instrument,
            List<VehicleInstrumentType> modules, @Nullable Quaterniondc orientation, Vec3 velocity,
            double pressure, double altitude) {
        return new VehicleInstrumentViewState.PanelReading(modules.stream()
            .map(type -> sample(instrument, type, orientation, velocity, pressure, altitude)).toList());
    }

    private static VehicleInstrumentViewState sample(VehicleInstrumentBlockEntity instrument, VehicleInstrumentType type,
            @Nullable Quaterniondc orientation, Vec3 velocity, double pressure, double altitude) {
        long key = instrument.getBlockPos().asLong();
        if (type == VehicleInstrumentType.AIR_PRESSURE) {
            return new VehicleInstrumentViewState.PressureReading(pressure, key);
        }
        if (type == VehicleInstrumentType.VERTICAL_SPEED) {
            return new VehicleInstrumentViewState.VerticalSpeedReading(velocity.y, key);
        }
        if (type == VehicleInstrumentType.ALTITUDE) {
            return new VehicleInstrumentViewState.AltitudeReading(altitude, key);
        }
        if (type.isSpeedometer()) {
            var unit = switch (type) {
                case SPEED_MPS -> Speedometer.Unit.METERS_PER_SECOND;
                case SPEED_KPH -> Speedometer.Unit.KILOMETERS_PER_HOUR;
                case SPEED_KNOTS -> Speedometer.Unit.KNOTS;
                default -> throw new IllegalStateException("Not a speedometer: " + type);
            };
            double value = unit.fromMetersPerSecond(horizontalSpeed(velocity));
            return new VehicleInstrumentViewState.SpeedReading(unit, Double.isFinite(value) ? Math.round(value) : Double.NaN, key);
        }

        var facing = instrument.getBlockState().getValue(VehicleInstrumentBaseBlock.FACING);
        Vec3 localRight = WorldUiSurfaceTransforms.rotateVectorForFacing(LOCAL_VEHICLE_RIGHT, facing);
        Vector3d right = new Vector3d(localRight.x, 0, localRight.z);
        Vector3d forward = new Vector3d(right.z, 0, -right.x);
        Vector3d up = new Vector3d(0, 1, 0);
        if (orientation != null) {
            orientation.transform(right);
            orientation.transform(forward);
            orientation.transform(up);
        }
        return switch (type) {
            case COMPASS -> new VehicleInstrumentViewState.CompassReading(new Compass.Orientation(
                new Vec3(right.x, right.y, right.z), new Vec3(forward.x, forward.y, forward.z)));
            case ATTITUDE -> new VehicleInstrumentViewState.AttitudeReading(
                orientation == null ? Double.NaN : Math.toDegrees(Math.atan2(-right.y, up.y)),
                orientation == null ? Double.NaN : Math.toDegrees(Math.asin(Math.clamp(forward.y, -1.0D, 1.0D))));
            case TRACK_DEVIATION -> new VehicleInstrumentViewState.TrackReading(
                orientation == null ? 0.0D : courseDeviation(forward, velocity));
            default -> throw new IllegalStateException("Instrument reading was not handled: " + type);
        };
    }

    private static double courseDeviation(Vector3d forward, Vec3 velocity) {
        if (!Double.isFinite(velocity.x) || !Double.isFinite(velocity.z)
            || velocity.horizontalDistanceSqr() == 0.0D
            || forward.x * forward.x + forward.z * forward.z < 1.0e-8D) return 0.0D;
        return Math.toDegrees(Math.atan2(forward.x * velocity.z - forward.z * velocity.x,
            forward.x * velocity.x + forward.z * velocity.z));
    }

    private static double horizontalSpeed(Vec3 velocity) {
        return Double.isFinite(velocity.x) && Double.isFinite(velocity.z) ? Math.hypot(velocity.x, velocity.z) : Double.NaN;
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(VehicleInstrumentWorldUi.DEFINITION_ID,
            VehicleInstrumentViewState.PanelReading.class, (context, panel) -> {
                int slot = VehicleInstrumentWorldUi.slotIndex(context.surfaceId());
                if (slot >= 0 && slot < panel.slots().size()) renderDial(context, panel.slots().get(slot), slot);
            });
    }

    private static void renderDial(WorldUiRenderContext context, VehicleInstrumentViewState state, int slot) {
        var bounds = VehicleInstrumentWorldUi.BOUNDS;
        double layer = WorldUiRenderLayers.CONTENT;
        switch (state) {
            case VehicleInstrumentViewState.CompassReading reading -> COMPASS.render(context, reading.orientation(), bounds, layer);
            case VehicleInstrumentViewState.AttitudeReading reading -> ATTITUDE.render(context,
                reading.rollDegrees(), reading.pitchDegrees(), bounds, layer,
                ATTITUDE_MESHES.stateFor(context.anchor().controllerPos().asLong()).get(slot));
            case VehicleInstrumentViewState.VerticalSpeedReading reading -> VERTICAL_SPEED.renderAnimated(context,
                reading.metersPerSecond(), bounds, layer, DIAL_ANIMATIONS.stateFor(reading.animationKey()).get(slot).verticalSpeed());
            case VehicleInstrumentViewState.TrackReading reading -> TRACK.render(context, reading.deviationDegrees(), bounds, layer);
            case VehicleInstrumentViewState.SpeedReading reading -> SPEEDOMETERS.get(reading.unit()).renderAnimated(context,
                reading.value(), bounds, layer, DIAL_ANIMATIONS.stateFor(reading.animationKey()).get(slot).speed());
            case VehicleInstrumentViewState.AltitudeReading reading -> ALTIMETER.renderAnimated(context,
                reading.meters(), bounds, layer, DIAL_ANIMATIONS.stateFor(reading.animationKey()).get(slot).altitude());
            case VehicleInstrumentViewState.PressureReading reading -> AIR_PRESSURE.renderAnimated(context,
                reading.relativePressurePercent(), bounds, layer, DIAL_ANIMATIONS.stateFor(reading.animationKey()).get(slot).pressure());
        }
    }
}
