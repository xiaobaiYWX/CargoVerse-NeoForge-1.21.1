package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.simulated_team.simulated.ponder.SmoothMovementUtils;
import dev.simulated_team.simulated.ponder.instructions.CustomAnimateParrotInstruction;
import dev.simulated_team.simulated.ponder.instructions.CustomAnimateWorldSectionInstruction;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class SlideRailScene {
    private static final BlockPos LEFT_STOP = new BlockPos(2, 3, 5);
    private static final BlockPos RIGHT_STOP = new BlockPos(15, 3, 5);
    private static final BlockPos FIRST_RAIL = LEFT_STOP.east();
    private static final BlockPos LAST_RAIL = RIGHT_STOP.west();
    private static final BlockPos LEFT_LEVER = FIRST_RAIL.below().south();
    private static final BlockPos RIGHT_LEVER = LAST_RAIL.below().south();
    private static final BlockPos TROLLEY = new BlockPos(1, 1, 10);
    private static final Vec3 TROLLEY_ORIGIN = Vec3.atBottomCenterOf(TROLLEY);
    private static final Vec3 SEAT_OFFSET = new Vec3(0, 2.47, 0);
    private static final Vec3 RAIL_PIVOT = new Vec3(9, 3.375, 5.5);
    private static final Vec3 CAPTURE_POINT = new Vec3(7.5, RAIL_PIVOT.y, RAIL_PIVOT.z);
    private static final Vec3 TROLLEY_START = CAPTURE_POINT.add(0, 1.25, 0);
    private static final Vec3 PARROT_START = TROLLEY_START.add(SEAT_OFFSET);
    private static final double TILT = 13;
    private static final int POWER_RANGE = 8;
    private static final int CAPTURE_TICKS = 22;
    private static final int CAPTION_Y = 150;
    private static final Vec3 LIFT = new Vec3(0, 2.25, 0);

    private SlideRailScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.SLIDE_RAIL_SCENE, "Using Mechanical Rails");
        scene.configureBasePlate(0, 0, 18);
        scene.scaleSceneView(.55F);
        scene.setSceneOffsetY(-.2F);
        scene.removeShadow();
        scene.addInstruction(ponder -> {
            ponder.getTransform().yRotation.startWithValue(-10);
            ponder.getTransform().xRotation.startWithValue(-30);
        });

        var select = util.select();
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(select.fromTo(LEFT_STOP.atY(1), RIGHT_STOP.atY(1)), Direction.UP);
        var assembly = select.fromTo(LEFT_STOP.below(), RIGHT_STOP)
            .add(select.position(LEFT_LEVER)).add(select.position(RIGHT_LEVER));
        var rail = scene.world().showIndependentSection(assembly, Direction.DOWN);
        scene.world().configureCenterOfRotation(rail, RAIL_PIVOT);
        setPower(scene, util, false, false);
        scene.idle(16);

        scene.overlay().showOutline(PonderPalette.BLUE, "straight_rails", select.fromTo(FIRST_RAIL, LAST_RAIL), 83);
        caption(scene, 92, "Mechanical rails guide a trolley along a straight path.");
        scene.idle(99);

        var stops = select.position(LEFT_STOP).add(select.position(RIGHT_STOP));
        scene.overlay().showOutline(PonderPalette.GREEN, "rail_stops", stops, 81);
        caption(scene, 88, "Buffer stops at the ends keep a captured trolley from sliding off the rails.");
        scene.idle(97);

        caption(scene, 115, "Like powered rails, a redstone source activates up to eight connected rails in each direction. Mechanical rails do not propel the trolley.");
        scene.overlay().showControls(util.vector().centerOf(LEFT_LEVER), Pointing.DOWN, 25).rightClick();
        scene.idle(24);
        setPower(scene, util, true, false);
        scene.effects().indicateRedstone(LEFT_LEVER);
        scene.overlay().showOutline(PonderPalette.RED, "powered_span",
            select.fromTo(FIRST_RAIL, FIRST_RAIL.east(POWER_RANGE)), 58);
        scene.idle(99);

        caption(scene, 112, "Power both ends to activate the full track. Only an activated rail can capture an approaching trolley.");
        scene.overlay().showControls(util.vector().centerOf(RIGHT_LEVER), Pointing.DOWN, 23).rightClick();
        scene.idle(24);
        setPower(scene, util, true, true);
        scene.effects().indicateRedstone(RIGHT_LEVER);
        scene.idle(11);

        var trolley = scene.world().showIndependentSectionImmediately(select.fromTo(TROLLEY, TROLLEY.above(2)));
        scene.world().configureCenterOfRotation(trolley, TROLLEY_ORIGIN);
        scene.addInstruction(ponder -> ponder.resolve(trolley).setAnimatedOffset(TROLLEY_START.subtract(TROLLEY_ORIGIN), true));
        var parrot = scene.special().createBirb(PARROT_START, () -> new ParrotPose.FaceVecPose() {
            @Override protected Vec3 getFacedVec(PonderScene ponder) {
                return new Vec3(9, 6.5, 26);
            }
        });
        scene.idle(17);
        scene.addInstruction(ponder -> ponder.addElement(
            new TrolleyPlayback(ponder.resolve(rail), ponder.resolve(trolley), ponder.resolve(parrot),
                ponder.getCurrentTime())));
        scene.idle(CAPTURE_TICKS + 13);
        scene.effects().indicateSuccess(BlockPos.containing(CAPTURE_POINT));
        scene.idle(16);

        caption(scene, 153, "Lift the track and tip it to the right. Gravity rolls the trolley down to the buffer stop.");
        scene.addInstruction(CustomAnimateWorldSectionInstruction.move(rail, LIFT, 31, SmoothMovementUtils.cubicSmoothing()));
        scene.idle(33);
        tilt(scene, rail, -TILT, 29);
        scene.idle(93);

        caption(scene, 86, "Bring the track back to level. The trolley stays at the right end.");
        tilt(scene, rail, TILT, 32);
        scene.idle(62);

        caption(scene, 48, "Tip the track the other way and the trolley rolls left.");
        tilt(scene, rail, TILT, 29);
        scene.idle(25);

        caption(scene, 122, "Switch off both levers while the trolley is moving. An unpowered rail locks a captured trolley in place, even on a slope.");
        showStopControl(scene, RIGHT_LEVER);
        showStopControl(scene, LEFT_LEVER);
        setPower(scene, util, false, false);
        scene.idle(124);

        scene.addInstruction(ponder -> ponder.forEach(TrolleyPlayback.class, playback -> playback.riderSeated = false));
        scene.special().changeBirbPose(parrot, ParrotPose.FlappyPose::new);
        scene.special().rotateParrot(parrot, -8, 85, 0, 9);
        scene.addInstruction(CustomAnimateParrotInstruction.move(parrot, new Vec3(-1, 1, 0), 10,
            SmoothMovementUtils.quadraticRise()));
        scene.idle(10);
        scene.special().moveParrot(parrot, new Vec3(-18, 4, 1), 38);
        scene.idle(39);
        scene.special().hideElement(parrot, Direction.WEST);
        scene.idle(15);
        scene.markAsFinished();
    }

    private static void setPower(SceneBuilder scene, SceneBuildingUtil util, boolean left, boolean right) {
        scene.world().modifyBlock(LEFT_LEVER, state -> state.setValue(BlockStateProperties.POWERED, left), false);
        scene.world().modifyBlock(RIGHT_LEVER, state -> state.setValue(BlockStateProperties.POWERED, right), false);
        scene.world().modifyBlocks(util.select().fromTo(FIRST_RAIL, LAST_RAIL),
            state -> state.setValue(CargoRailBlock.POWERED, false), false);
        if (left) powerRange(scene, util, FIRST_RAIL, FIRST_RAIL.east(POWER_RANGE));
        if (right) powerRange(scene, util, LAST_RAIL.west(POWER_RANGE), LAST_RAIL);
    }

    private static void powerRange(SceneBuilder scene, SceneBuildingUtil util, BlockPos from, BlockPos to) {
        scene.world().modifyBlocks(util.select().fromTo(from, to), state -> state.setValue(CargoRailBlock.POWERED, true), false);
    }

    private static void tilt(SceneBuilder scene, ElementLink<WorldSectionElement> rail, double angle, int ticks) {
        scene.addInstruction(CustomAnimateWorldSectionInstruction.rotate(rail, new Vec3(0, 0, angle),
            ticks, SmoothMovementUtils.cubicSmoothing()));
        scene.idle(ticks);
    }

    private static void showStopControl(SceneBuilder scene, BlockPos lever) {
        Vec3 offset = lever.getCenter().subtract(RAIL_PIVOT).zRot((float) -Math.toRadians(TILT));
        scene.overlay().showControls(RAIL_PIVOT.add(LIFT).add(offset), Pointing.UP, 26).rightClick();
    }

    private static void caption(SceneBuilder scene, int duration, String text) {
        scene.overlay().showText(duration).text(text).independent(CAPTION_Y).attachKeyFrame();
    }

    /** Plays gravity along the rail in its local space and keeps the trolley and rider attached to that pose. */
    private static final class TrolleyPlayback extends PonderElementBase {
        private static final double MIN_X = LEFT_STOP.getX() + .5 + .51;
        private static final double MAX_X = RIGHT_STOP.getX() + .5 - .51;
        private static final double GRAVITY_PER_TICK = 9.8 / (20 * 20);
        private final WorldSectionElement rail;
        private final WorldSectionElement trolley;
        private final ParrotElement parrot;
        private final int startTick;
        private double x = CAPTURE_POINT.x;
        private double speed;
        private boolean riderSeated = true;

        private TrolleyPlayback(WorldSectionElement rail, WorldSectionElement trolley, ParrotElement parrot, int startTick) {
            this.rail = rail;
            this.trolley = trolley;
            this.parrot = parrot;
            this.startTick = startTick;
        }

        @Override public void tick(PonderScene scene) {
            int elapsed = scene.getCurrentTime() - startTick;
            if (elapsed < CAPTURE_TICKS) {
                showPose(TROLLEY_START.lerp(CAPTURE_POINT, Mth.smoothstep((double) elapsed / CAPTURE_TICKS)), 0);
                return;
            }

            double angle = rail.getAnimatedRotation().z;
            double radians = Math.toRadians(angle);
            BlockPos contact = BlockPos.containing(x, FIRST_RAIL.getY(), RAIL_PIVOT.z);
            if (scene.getWorld().getBlockState(contact).getValue(CargoRailBlock.POWERED)) {
                speed -= Math.sin(radians) * GRAVITY_PER_TICK;
                double next = x + speed;
                x = Mth.clamp(next, MIN_X, MAX_X);
                if (x != next) speed = 0;
            } else {
                speed = 0;
            }
            Vec3 offset = new Vec3(x - RAIL_PIVOT.x, 0, 0).zRot((float) -radians);
            showPose(RAIL_PIVOT.add(rail.getAnimatedOffset()).add(offset), angle);
        }

        private void showPose(Vec3 anchor, double angle) {
            Vec3 offset = anchor.subtract(TROLLEY_ORIGIN);
            trolley.setAnimatedOffset(offset, false);
            trolley.setAnimatedRotation(new Vec3(0, 0, angle), false);
            if (riderSeated) {
                Vec3 seat = anchor.add(SEAT_OFFSET.zRot((float) -Math.toRadians(angle)));
                parrot.setPositionOffset(seat.subtract(PARROT_START), false);
            }
        }
    }
}
