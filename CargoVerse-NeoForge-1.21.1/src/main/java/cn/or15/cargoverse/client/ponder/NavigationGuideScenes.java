package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.client.ponder.NavigationGuidePonderPlayback.Gear;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import cn.or15.cargoverse.navigation.NavigationSteering;
import cn.or15.cargoverse.registry.ModItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.simulated_team.simulated.ponder.SmoothMovementUtils;
import dev.simulated_team.simulated.ponder.instructions.CustomAnimateWorldSectionInstruction;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderScene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

final class NavigationGuideScenes {
    private static final BlockPos BENCH_GUIDE = new BlockPos(4, 3, 4);
    private static final BlockPos BENCH_LODESTONE = new BlockPos(1, 4, 1);
    private static final BlockPos BENCH_BEACON = new BlockPos(7, 1, 8);
    private static final BlockPos SHIP_GUIDE = new BlockPos(6, 5, 7);
    private static final BlockPos SHIP_LODESTONE = new BlockPos(1, 7, 1);
    private static final BlockPos SHIP_BEACON = new BlockPos(12, 1, 13);
    private static final BlockPos SHIP_SEAT = new BlockPos(8, 4, 7);
    private static final BlockPos SHIP_RUDDER_BEARING = new BlockPos(5, 3, 7);
    private static final Vec3 BENCH_FORWARD = new Vec3(-1, 0, 0);
    private static final Vec3 SHIP_FORWARD = new Vec3(1, 0, 0);

    private NavigationGuideScenes() {}

    static void controls(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.NAVIGATION_GUIDE_CONTROLS_SCENE, "Powering and Aiming the Navigation Guide");
        frame(scene, 9, .77F, -.45F, -33, -36);
        var select = util.select();
        var input = select.fromTo(3, 1, 0, 4, 2, 4);
        var shaft = BENCH_GUIDE.below();
        Vec3 guidePoint = util.vector().topOf(BENCH_GUIDE);
        Vec3 pivot = Vec3.atCenterOf(BENCH_GUIDE);
        var westCog = BENCH_GUIDE.west();
        var eastCog = BENCH_GUIDE.east();
        var westLargeCog = westCog.south().west();
        var eastLargeCog = eastCog.north().east();

        scene.showBasePlate();
        scene.idle(10);
        var bench = scene.world().showIndependentSection(select.fromTo(2, 3, 3, 6, 3, 5), Direction.DOWN);
        scene.world().configureCenterOfRotation(bench, pivot);
        NavigationGuidePonderPlayback.begin(scene, bench, BENCH_GUIDE, pivot,
            List.of(new Gear(westCog, BENCH_GUIDE, -1), new Gear(eastCog, BENCH_GUIDE, -1),
                new Gear(westLargeCog, westCog, .5F), new Gear(eastLargeCog, eastCog, .5F)));
        scene.idle(15);
        caption(scene, 79, "A navigation guide turns rotational power into steering corrections for a vehicle.");
        scene.idle(87);

        scene.world().showSection(input, Direction.UP);
        scene.idle(10);
        for (int z = 1; z <= 4; z++) {
            int rpm = z % 2 == 0 ? 32 : -32;
            scene.world().modifyBlockEntity(new BlockPos(4, 1, z), KineticBlockEntity.class, cog -> cog.setSpeed(rpm));
        }
        scene.world().modifyBlockEntity(new BlockPos(3, 1, 0), KineticBlockEntity.class, cog -> cog.setSpeed(16));
        scene.world().modifyBlockEntity(shaft, KineticBlockEntity.class, axle -> axle.setSpeed(32));
        NavigationGuidePonderPlayback.power(scene);
        scene.overlay().showOutline(PonderPalette.BLUE, "guide_input", select.position(shaft), 76);
        caption(scene, 90, "Drive the guide through the shaft underneath. Its side gears stay still until a destination is set.");
        scene.idle(105);

        scene.world().showSection(select.fromTo(BENCH_LODESTONE.atY(1), BENCH_LODESTONE), Direction.DOWN);
        scene.world().showSection(beaconSection(util, BENCH_BEACON), Direction.DOWN);
        caption(scene, 118, "Right-click the guide with a calibrated compass, a recovery compass, or a Shipping Handbook with a destination selected.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 32).rightClick().withItem(compass(scene, BENCH_LODESTONE));
        scene.idle(38);
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 32).rightClick().withItem(Items.RECOVERY_COMPASS.getDefaultInstance());
        scene.idle(38);
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 32).rightClick()
            .withItem(ModItems.PLAYER_SHIPPING_PROFILE.get().getDefaultInstance());
        scene.idle(47);

        caption(scene, 104, "Set the lodestone as the destination. The arrow points to it, and small cogs on the sides carry the steering output.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 22).rightClick().withItem(compass(scene, BENCH_LODESTONE));
        scene.idle(22);
        setTarget(scene, util, BENCH_GUIDE, BENCH_LODESTONE, BENCH_LODESTONE, 58);
        scene.idle(10);
        double lodestoneYaw = yawTo(pivot, BENCH_FORWARD, BENCH_LODESTONE);
        turn(scene, bench, lodestoneYaw, 37);
        scene.idle(49);

        caption(scene, 120, "A compass bound to a navigation tower can replace the destination. The guide reverses its output if the shorter turn is now in the other direction.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 25).rightClick().withItem(compass(scene, BENCH_BEACON));
        scene.idle(25);
        setTarget(scene, util, BENCH_GUIDE, BENCH_BEACON, beaconRotor(BENCH_BEACON), 72);
        scene.idle(10);
        turn(scene, bench, Mth.wrapDegrees(yawTo(pivot, BENCH_FORWARD, BENCH_BEACON) - lodestoneYaw), 61);
        scene.idle(38);
        scene.markAsFinished();
    }

    static void airship(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.NAVIGATION_GUIDE_AIRSHIP_SCENE, "Steering an Airship and Tuning PID");
        frame(scene, 15, .51F, -.35F, -27, -32);
        var select = util.select();
        var rudderBlocks = select.fromTo(3, 2, 7, 4, 4, 7).add(select.position(SHIP_RUDDER_BEARING.below()));
        var shipBlocks = select.fromTo(3, 2, 3, 10, 5, 11).substract(rudderBlocks);
        Vec3 pivot = Vec3.atCenterOf(SHIP_GUIDE).add(0, -1.5, 0);
        Vec3 guidePoint = util.vector().topOf(SHIP_GUIDE);
        Vec3 pilotSeat = Vec3.atBottomCenterOf(SHIP_SEAT).add(0, .45, 0);
        BlockPos smallCog = SHIP_GUIDE.west();
        BlockPos northPropeller = new BlockPos(4, 3, 5);
        BlockPos southPropeller = new BlockPos(4, 3, 9);

        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(select.fromTo(SHIP_LODESTONE.atY(1), SHIP_LODESTONE), Direction.DOWN);
        scene.world().showSection(beaconSection(util, SHIP_BEACON), Direction.DOWN);
        var ship = scene.world().showIndependentSection(shipBlocks, Direction.DOWN);
        var rudder = scene.world().showIndependentSection(rudderBlocks, Direction.DOWN);
        scene.world().configureCenterOfRotation(ship, pivot);
        scene.world().configureCenterOfRotation(rudder, SHIP_RUDDER_BEARING.getCenter());
        NavigationGuidePonderPlayback.begin(scene, ship, SHIP_GUIDE, pivot,
            List.of(new Gear(smallCog, SHIP_GUIDE, -1)));
        NavigationGuidePonderPlayback.rudder(scene, rudder, SHIP_RUDDER_BEARING);
        scene.world().modifyBlockEntity(northPropeller, KineticBlockEntity.class, propeller -> propeller.setSpeed(32));
        scene.world().modifyBlockEntity(southPropeller, KineticBlockEntity.class, propeller -> propeller.setSpeed(32));
        scene.world().modifyBlockEntity(SHIP_GUIDE.below(), KineticBlockEntity.class, shaft -> shaft.setSpeed(32));
        scene.idle(16);
        var parrot = scene.special().createBirb(pilotSeat, () -> new ParrotPose.FaceVecPose() {
            @Override protected Vec3 getFacedVec(PonderScene ponder) {
                return SHIP_FORWARD.yRot((float) Math.toRadians(ponder.resolve(ship).getAnimatedRotation().y));
            }
        });
        NavigationGuidePonderPlayback.seat(scene, parrot, pilotSeat);
        NavigationGuidePonderPlayback.power(scene);
        caption(scene, 91, "The propellers keep pushing the airship forward. The guide moves the rudder to correct its heading.");
        scene.idle(101);

        caption(scene, 105, "Set the lodestone as the destination. The airship turns until it faces the target.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 23).rightClick().withItem(compass(scene, SHIP_LODESTONE));
        scene.idle(24);
        setTarget(scene, util, SHIP_GUIDE, SHIP_LODESTONE, SHIP_LODESTONE, 69);
        double lodestoneYaw = yawTo(pivot, SHIP_FORWARD, SHIP_LODESTONE);
        turn(scene, ship, lodestoneYaw, 57);
        scene.idle(38);

        caption(scene, 89, "Switch the destination to the navigation tower. Watch what happens when the steering correction is too strong.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 23).rightClick().withItem(compass(scene, SHIP_BEACON));
        scene.idle(24);
        BlockPos rotor = beaconRotor(SHIP_BEACON);
        setTarget(scene, util, SHIP_GUIDE, SHIP_BEACON, rotor, 79);
        NavigationGuidePonderPlayback.gains(scene, new NavigationPidSettings(.10, 0, 0, 1.5));
        double towerTurn = Mth.wrapDegrees(yawTo(pivot, SHIP_FORWARD, SHIP_BEACON) - lodestoneYaw);
        double overshoot = Math.copySign(20, towerTurn);
        turn(scene, ship, towerTurn + overshoot, 68);
        turn(scene, ship, -2 * overshoot, 26);
        turn(scene, ship, 2 * overshoot, 26);

        caption(scene, 115, "In slow motion: the airship's momentum carries it past the target. Each correction sends it too far in the opposite direction.");
        scene.overlay().showLine(PonderPalette.GREEN, guidePoint, rotor.getCenter(), 115);
        turn(scene, ship, -2 * overshoot, 58);
        turn(scene, ship, 2 * overshoot, 58);

        caption(scene, 95, "Right-click with an empty hand to open PID settings. Tune the steering response for this vehicle.");
        scene.overlay().showControls(guidePoint, Pointing.DOWN, 29).rightClick();
        turn(scene, ship, -2 * overshoot, 58);
        turn(scene, ship, 2 * overshoot, 42);

        caption(scene, 137, "P reacts to the current heading error. I corrects persistent error. D responds to how fast the error is changing and can damp overshoot.");
        turn(scene, ship, -2 * overshoot, 47);
        turn(scene, ship, 2 * overshoot, 48);
        turn(scene, ship, -2 * overshoot, 47);

        caption(scene, 112, "After tuning, the corrections become smaller. Once the ship is within the dead zone around the target, the guide stops steering.");
        NavigationGuidePonderPlayback.gains(scene, new NavigationPidSettings(.028, 0, .012, 1.5));
        turn(scene, ship, overshoot * 1.29, 42);
        turn(scene, ship, -overshoot * .37, 28);
        turn(scene, ship, overshoot * .08, 23);
        scene.overlay().showLine(PonderPalette.GREEN, guidePoint, rotor.getCenter(), 22);
        scene.idle(24);
        scene.rotateCameraY(55);
        scene.idle(28);
        scene.special().changeBirbPose(parrot, ParrotPose.DancePose::new);
        scene.idle(57);
        scene.markAsFinished();
    }

    private static void frame(SceneBuilder scene, int basePlate, float scale, float offset, float yaw, float pitch) {
        scene.configureBasePlate(0, 0, basePlate);
        scene.scaleSceneView(scale);
        scene.setSceneOffsetY(offset);
        scene.removeShadow();
        scene.addInstruction(ponder -> {
            ponder.getTransform().yRotation.startWithValue(yaw);
            ponder.getTransform().xRotation.startWithValue(pitch);
        });
    }

    private static Selection beaconSection(SceneBuildingUtil util, BlockPos base) {
        return util.select().fromTo(base.west(), base.east().above(2));
    }

    private static BlockPos beaconRotor(BlockPos base) {
        return PlayerTradeBeaconBlock.Part.TOP_LEFT.position(base, Direction.SOUTH);
    }

    private static void caption(SceneBuilder scene, int duration, String text) {
        scene.overlay().showText(duration).text(text).independent().attachKeyFrame();
    }

    private static ItemStack compass(SceneBuilder scene, BlockPos target) {
        ItemStack compass = Items.COMPASS.getDefaultInstance();
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
            Optional.of(GlobalPos.of(scene.getScene().getWorld().dimension(), target)), false));
        return compass;
    }

    private static void setTarget(SceneBuilder scene, SceneBuildingUtil util, BlockPos guide, BlockPos target,
                                  BlockPos visibleMarker, int duration) {
        NavigationGuidePonderPlayback.target(scene, target);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().topOf(guide), visibleMarker.getCenter(), duration);
        scene.overlay().showOutline(PonderPalette.GREEN, "guide_target", util.select().position(visibleMarker), duration);
    }

    private static double yawTo(Vec3 pivot, Vec3 forward, BlockPos target) {
        return -NavigationSteering.headingError(forward, target.getCenter().subtract(pivot));
    }

    private static void turn(SceneBuilder scene, ElementLink<WorldSectionElement> section, double yaw, int ticks) {
        scene.addInstruction(CustomAnimateWorldSectionInstruction.rotate(section, new Vec3(0, yaw, 0),
            ticks, SmoothMovementUtils.cubicSmoothing()));
        scene.idle(ticks);
    }
}
