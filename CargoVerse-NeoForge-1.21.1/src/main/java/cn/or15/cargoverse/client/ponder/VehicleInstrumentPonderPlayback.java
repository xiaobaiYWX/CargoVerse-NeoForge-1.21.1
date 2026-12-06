package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.createmod.ponder.foundation.element.WorldSectionElementImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Presents telemetry from Ponder's vehicle section to the ordinary instrument renderer. */
public final class VehicleInstrumentPonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<VehicleInstrumentPonderPlayback> LINK =
        new ElementLinkImpl<>(VehicleInstrumentPonderPlayback.class);
    private static final double AIRFIELD_ELEVATION = 144;

    private final PonderScene scene;
    private final WorldSectionElementImpl balloon;
    private final Vec3 pivot;
    private final PoseStack poseStack = new PoseStack();
    private final Matrix4f renderedPose = new Matrix4f();
    private boolean flying;
    private int sampledTick = -1;
    private float sampledPartial;
    private Quaterniondc orientation;
    private Vec3 velocity = VehicleInstrumentMotion.UNAVAILABLE;

    private VehicleInstrumentPonderPlayback(PonderScene scene, WorldSectionElementImpl balloon, Vec3 pivot) {
        this.scene = scene;
        this.balloon = balloon;
        this.pivot = pivot;
    }

    static void begin(SceneBuilder scene, ElementLink<WorldSectionElement> balloon, Vec3 pivot) {
        scene.addInstruction(ponder -> {
            if (ponder.resolve(balloon) instanceof WorldSectionElementImpl section)
                ponder.linkElement(new VehicleInstrumentPonderPlayback(ponder, section, pivot), LINK);
        });
    }

    static void takeOff(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.flying = true;
            playback.sampledTick = -1;
        }));
    }

    public static @Nullable VehicleInstrumentPonderPlayback get(@Nullable Level level) {
        return level instanceof PonderLevel ponder && ponder.scene != null ? ponder.scene.resolve(LINK) : null;
    }

    public record Readings(@Nullable Quaterniondc orientation, Vec3 velocity, double pressurePercent, double altitude) {}

    public Readings readings(BlockPos position, float partialTick) {
        int tick = scene.getCurrentTime();
        if (tick != sampledTick || partialTick != sampledPartial) {
            sampledTick = tick;
            sampledPartial = partialTick;
            renderedPose.set(poseAt(partialTick));
            if (flying) {
                orientation = new Quaterniond(renderedPose.getNormalizedRotation(new Quaternionf()));
                // Use the pivot's translation as body velocity, independent of a panel's lever arm.
                var previous = transform(poseAt(0), pivot);
                var current = transform(poseAt(1), pivot);
                velocity = new Vec3(current.x - previous.x, current.y - previous.y, current.z - previous.z).scale(20);
            }
        }
        var positionInFlight = transform(renderedPose, position.getCenter());
        double altitude = AIRFIELD_ELEVATION + positionInFlight.y;
        double pressure = DimensionPhysicsData.getAirPressure(scene.getWorld(),
            new Vector3d(positionInFlight.x, altitude, positionInFlight.z));
        return new Readings(orientation, velocity, Double.isFinite(pressure) && pressure >= 0
            ? Math.rint(pressure * 100) : Double.NaN, Math.round(altitude));
    }

    private Matrix4f poseAt(float partialTick) {
        poseStack.setIdentity();
        balloon.transformMS(poseStack, partialTick);
        return poseStack.last().pose();
    }

    private static Vector3f transform(Matrix4f pose, Vec3 position) {
        return pose.transformPosition((float) position.x, (float) position.y, (float) position.z, new Vector3f());
    }
}
