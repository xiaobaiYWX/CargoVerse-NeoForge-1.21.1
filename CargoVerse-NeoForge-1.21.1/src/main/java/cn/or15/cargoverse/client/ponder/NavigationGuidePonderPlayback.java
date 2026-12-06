package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.NavigationGuideBlock;
import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import cn.or15.cargoverse.navigation.NavigationGuideOutputSpeed;
import cn.or15.cargoverse.navigation.NavigationPidController;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import cn.or15.cargoverse.navigation.NavigationSteering;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.simulated_team.simulated.content.blocks.torsion_spring.TorsionSpringBlockEntity;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Drives the real guide renderer and its demonstration transmission inside Ponder's virtual world. */
final class NavigationGuidePonderPlayback extends PonderElementBase {
    private static final ElementLinkImpl<NavigationGuidePonderPlayback> LINK =
        new ElementLinkImpl<>(NavigationGuidePonderPlayback.class);
    private static final float INPUT_RPM = 32;

    private final WorldSectionElement section;
    private final Vec3 pivot;
    private final Vec3 forward;
    private final NavigationGuideBlockEntity guide;
    private final CompoundTag clientState;
    private final List<Gear> gears;
    private final NavigationPidController controller = new NavigationPidController();
    private NavigationPidSettings settings = NavigationPidSettings.DEFAULT;
    private Vec3 target;
    private Rider rider;
    private Rudder rudder;
    private float rudderAngle;
    private boolean powered;
    private boolean stateChanged = true;

    private NavigationGuidePonderPlayback(PonderScene scene, WorldSectionElement section,
                                           BlockPos position, Vec3 pivot, List<Gear> gears) {
        this.section = section;
        this.pivot = pivot;
        this.guide = (NavigationGuideBlockEntity) scene.getWorld().getBlockEntity(position);
        this.forward = Vec3.atLowerCornerOf(guide.getBlockState().getValue(NavigationGuideBlock.HORIZONTAL_FACING).getNormal());
        this.clientState = guide.getUpdateTag(scene.getWorld().registryAccess());
        this.clientState.put("Source", NbtUtils.writeBlockPos(position.below()));
        this.clientState.remove("NeedsSpeedUpdate");
        this.gears = gears;
        setVisible(true);
    }

    static void begin(SceneBuilder scene, ElementLink<WorldSectionElement> section, BlockPos guide,
                      Vec3 pivot, List<Gear> gears) {
        scene.addInstruction(ponder -> {
            var playback = new NavigationGuidePonderPlayback(ponder, ponder.resolve(section), guide, pivot, gears);
            ponder.linkElement(playback, LINK);
            ponder.addElement(playback);
        });
    }

    static void power(SceneBuilder scene) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> playback.powered = true));
    }

    static void seat(SceneBuilder scene, ElementLink<ParrotElement> parrot, Vec3 seat) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback ->
            playback.rider = new Rider(ponder.resolve(parrot), seat)));
    }

    static void rudder(SceneBuilder scene, ElementLink<WorldSectionElement> section, BlockPos bearing) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            var world = ponder.getWorld();
            playback.rudder = new Rudder(ponder.resolve(section), bearing.getCenter().subtract(playback.pivot),
                (MechanicalBearingBlockEntity) world.getBlockEntity(bearing),
                (TorsionSpringBlockEntity) world.getBlockEntity(bearing.above()));
        }));
    }

    static void target(SceneBuilder scene, BlockPos position) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            var target = GlobalPos.of(ponder.getWorld().dimension(), position);
            playback.clientState.put("Destination", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, target).getOrThrow());
            playback.target = Vec3.atCenterOf(position);
            playback.controller.reset();
            playback.stateChanged = true;
        }));
    }

    static void gains(SceneBuilder scene, NavigationPidSettings settings) {
        scene.addInstruction(ponder -> ponder.runWith(LINK, playback -> {
            playback.settings = settings;
            playback.clientState.put("PidSettings", settings.toTag());
            playback.controller.reset();
            playback.stateChanged = true;
        }));
    }

    @Override
    public void tick(PonderScene scene) {
        double yawDegrees = section.getAnimatedRotation().y;
        float yaw = (float) Math.toRadians(yawDegrees);
        // Both templates pivot directly under the guide, so yaw alone changes its heading.
        float heading = target == null ? 0 : (float) NavigationSteering.headingError(forward.yRot(yaw), target.subtract(pivot));
        float input = powered ? INPUT_RPM : 0;
        int output = NavigationGuideOutputSpeed.quantize(
            controller.outputSpeed(input, target != null, heading, 1.0 / 20, settings), input);
        float modifier = input == 0 ? 0 : output / input;
        if (stateChanged || input != clientState.getFloat("Speed") || heading != clientState.getFloat("Heading")
            || modifier != clientState.getFloat("OutputModifier")) {
            clientState.putFloat("Speed", input);
            clientState.putFloat("Heading", heading);
            clientState.putFloat("OutputModifier", modifier);
            guide.readClient(clientState, scene.getWorld().registryAccess());
            stateChanged = false;
        }
        for (Gear gear : gears) {
            float speed = output * gear.ratio();
            var kinetic = (KineticBlockEntity) scene.getWorld().getBlockEntity(gear.position());
            if (kinetic.getSpeed() == speed) continue;
            float previous = kinetic.getSpeed();
            kinetic.source = gear.source();
            kinetic.setSpeed(speed);
            NavigationOutputRotationPhases.kineticUpdated(kinetic, previous);
        }
        if (rider != null) {
            Vec3 offset = rider.seat().subtract(pivot);
            rider.parrot().setPositionOffset(offset.yRot(yaw).subtract(offset), false);
        }
        if (rudder != null) {
            // The spring moves the rudder within its local travel. The two propellers run independently.
            rudderAngle = Mth.lerp(.27F, rudderAngle, 45 * modifier);
            if (modifier == 0 && Math.abs(rudderAngle) < .05F) rudderAngle = 0;
            rudder.section().setAnimatedOffset(rudder.hinge().yRot(yaw).subtract(rudder.hinge()), false);
            rudder.section().setAnimatedRotation(new Vec3(0, yawDegrees + rudderAngle, 0), false);
            rudder.bearing().setAngle(rudderAngle);
            rudder.spring().setAngle(rudderAngle);
        }
    }

    record Gear(BlockPos position, BlockPos source, float ratio) {}
    private record Rider(ParrotElement parrot, Vec3 seat) {}
    private record Rudder(WorldSectionElement section, Vec3 hinge, MechanicalBearingBlockEntity bearing,
                          TorsionSpringBlockEntity spring) {}
}
