package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.VehicleInstrumentTestBlock;
import cn.or15.cargoverse.blockentity.VehicleInstrumentTestBlockEntity;
import cn.or15.cargoverse.client.gui.instrument.AttitudeIndicator;
import cn.or15.cargoverse.client.gui.instrument.Compass;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.TrackDeviationIndicator;
import cn.or15.cargoverse.client.gui.instrument.VerticalSpeedIndicator;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.test.VehicleInstrumentTestViewState;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.test.VehicleInstrumentTestWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.lang.ref.WeakReference;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** This host obtains its own live Sable data and passes only each instrument's required inputs. */
public final class VehicleInstrumentTestRenderer implements BlockEntityRenderer<VehicleInstrumentTestBlockEntity> {
    private static final Compass COMPASS = new Compass(InstrumentInfo.localized("test_compass"));
    private static final AttitudeIndicator ATTITUDE = new AttitudeIndicator(InstrumentInfo.localized("test_attitude"));
    private static final VerticalSpeedIndicator VERTICAL_SPEED =
        new VerticalSpeedIndicator(InstrumentInfo.localized("test_vertical_speed"));
    private static final TrackDeviationIndicator TRACK_DEVIATION = new TrackDeviationIndicator();
    private static final InstrumentStateCache<VerticalSpeedIndicator.AnimationState> SPEED_ANIMATIONS =
        new InstrumentStateCache<>(ignored -> VERTICAL_SPEED.createAnimationState());
    private static WeakReference<Level> animationLevel = new WeakReference<>(null);
    private final Font font;

    public VehicleInstrumentTestRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(VehicleInstrumentTestBlockEntity fixture, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        var target = fixture.worldUiTargetSnapshot();
        if (animationLevel.get() != fixture.getLevel()) {
            SPEED_ANIMATIONS.clear();
            animationLevel = new WeakReference<>(fixture.getLevel());
        }
        int light = fixture.getLevel() == null ? packedLight : LevelRenderer.getLightColor(fixture.getLevel(),
            fixture.getBlockPos().relative(fixture.getBlockState().getValue(VehicleInstrumentTestBlock.FACING)));
        WorldUiWorldRenderer.render(target, sample(fixture,
            target.requireSurface(VehicleInstrumentTestWorldUi.MAIN_SURFACE_ID), partialTick),
            partialTick, poseStack, buffers, this.font, Vec3.atLowerCornerOf(fixture.getBlockPos()), light, packedOverlay);
    }

    private static VehicleInstrumentTestViewState sample(VehicleInstrumentTestBlockEntity fixture,
                                                         SurfaceAnchor anchor, float partialTick) {
        Vector3d right = new Vector3d(anchor.right().x, 0, anchor.right().z);
        Vector3d forward = new Vector3d(right.z, 0, -right.x);
        Vector3d up = new Vector3d(0, 1, 0);
        double roll = Double.NaN;
        double pitch = Double.NaN;
        double speed = Double.NaN;
        double trackDeviation = 0.0D;
        if (fixture.getLevel() != null) {
            var subLevel = Sable.HELPER.getContaining(fixture);
            if (subLevel instanceof ClientSubLevel vehicle && !vehicle.isRemoved()) {
                var pose = vehicle.renderPose(partialTick);
                if (pose != null) {
                    pose.orientation().transform(right);
                    pose.orientation().transform(forward);
                    pose.orientation().transform(up);
                    roll = Math.toDegrees(Math.atan2(-right.y, up.y));
                    pitch = Math.toDegrees(Math.asin(Math.clamp(forward.y, -1.0D, 1.0D)));
                    Vec3 velocity = fixture.linearVelocity();
                    speed = velocity.y;
                    trackDeviation = trackDeviation(forward, velocity);
                }
            }
        }
        return new VehicleInstrumentTestViewState(0L, fixture.getBlockPos().asLong(),
            new Compass.Orientation(new Vec3(right.x, right.y, right.z),
                new Vec3(forward.x, forward.y, forward.z)), roll, pitch, speed, trackDeviation);
    }

    /** Horizontal world course relative to the bow, independent of the camera and roll. */
    private static double trackDeviation(Vector3d forward, Vec3 velocity) {
        if (!Double.isFinite(velocity.x) || !Double.isFinite(velocity.z)
            || velocity.horizontalDistanceSqr() == 0.0D
            || forward.x * forward.x + forward.z * forward.z < 1.0e-8D) return 0.0D;
        return Math.toDegrees(Math.atan2(forward.x * velocity.z - forward.z * velocity.x,
            forward.x * velocity.x + forward.z * velocity.z));
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(VehicleInstrumentTestWorldUi.DEFINITION_ID,
            VehicleInstrumentTestViewState.class, VehicleInstrumentTestRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context, VehicleInstrumentTestViewState state) {
        if (!context.surfaceId().equals(VehicleInstrumentTestWorldUi.MAIN_SURFACE_ID)) return;
        COMPASS.render(context, state.compassOrientation(), VehicleInstrumentTestWorldUi.COMPASS_BOUNDS,
            WorldUiRenderLayers.CONTENT);
        // Sable's interpolated render pose is already smooth; adding a second attitude tween would lag.
        ATTITUDE.render(context, state.rollDegrees(), state.pitchDegrees(), VehicleInstrumentTestWorldUi.ATTITUDE_BOUNDS,
            WorldUiRenderLayers.CONTENT);
        VERTICAL_SPEED.renderAnimated(context, state.verticalSpeed(), VehicleInstrumentTestWorldUi.VERTICAL_SPEED_BOUNDS,
            WorldUiRenderLayers.CONTENT, SPEED_ANIMATIONS.stateFor(state.animationKey()));
        TRACK_DEVIATION.render(context, state.trackDeviationDegrees(), VehicleInstrumentTestWorldUi.TRACK_DEVIATION_BOUNDS,
            WorldUiRenderLayers.CONTENT);
    }
}
