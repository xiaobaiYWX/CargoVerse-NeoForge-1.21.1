package cn.or15.cargoverse.rail;

import cn.or15.cargoverse.blockentity.CargoRailTrolleyBlockEntity;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3d;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** World coverage for straight-rail placement, power propagation and Sable trolley attachments. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class CargoRailGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos CENTRE = new BlockPos(4, 2, 4);
    private CargoRailGameTests() {}

    @GameTest(template = TEMPLATE, batch = "rail_power", timeoutTicks = 40)
    public static void powerExtendsEightCellsBothWaysAndClearsAcrossBreaks(GameTestHelper helper) {
        for (int offset = -9; offset <= 9; offset++) place(helper, CENTRE.east(offset), Direction.UP, Direction.Axis.X);
        helper.setBlock(CENTRE.north(), Blocks.REDSTONE_BLOCK);
        assertPower(helper, CENTRE, true);
        for (int offset = 1; offset <= 8; offset++) {
            assertPower(helper, CENTRE.east(offset), true);
            assertPower(helper, CENTRE.west(offset), true);
        }
        assertPower(helper, CENTRE.east(9), false);
        assertPower(helper, CENTRE.west(9), false);

        helper.setBlock(CENTRE.east(3), Blocks.AIR);
        assertPower(helper, CENTRE.east(4), false);
        assertPower(helper, CENTRE.west(8), true);
        place(helper, CENTRE.east(3), Direction.UP, Direction.Axis.Z);
        assertPower(helper, CENTRE.east(4), false);
        helper.setBlock(CENTRE.east(3), Blocks.AIR);
        place(helper, CENTRE.east(3), Direction.UP, Direction.Axis.X);
        assertPower(helper, CENTRE.east(8), true);

        // A second direct source extends coverage without allowing latched POWERED neighbours.
        helper.setBlock(CENTRE.east(8).north(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(CENTRE.north(), Blocks.AIR);
        assertPower(helper, CENTRE, true);
        assertPower(helper, CENTRE.west(), false);
        helper.setBlock(CENTRE.east(8).north(), Blocks.AIR);
        for (int offset = -9; offset <= 9; offset++) assertPower(helper, CENTRE.east(offset), false);
        helper.setBlock(CENTRE.east(3), ModBlocks.CARGO_RAIL_STOP.get().defaultBlockState()
            .setValue(CargoRailBlock.AXIS, Direction.Axis.X).setValue(CargoRailBlock.FACING, Direction.UP));
        helper.setBlock(CENTRE.north(), Blocks.REDSTONE_BLOCK);
        assertPower(helper, CENTRE.east(2), true);
        assertPower(helper, CENTRE.east(4), false);
        helper.setBlock(CENTRE.north(), Blocks.AIR);
        helper.setBlock(CENTRE.east(3).north(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(!helper.getBlockState(CENTRE.east(3)).hasProperty(CargoRailBlock.POWERED),
            "A bumper must have no charged state");
        assertPower(helper, CENTRE.east(2), false);
        assertPower(helper, CENTRE.east(4), false);
        helper.setBlock(CENTRE.east(3).north(), Blocks.AIR);
        for (int offset = -9; offset <= 9; offset++) {
            helper.setBlock(CENTRE.east(offset), Blocks.AIR);
            helper.setBlock(CENTRE.east(offset).below(), Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "rail_placement", timeoutTicks = 40)
    public static void placementInheritsMountingPlaneAndAlignsToExistingStraightRail(GameTestHelper helper) {
        for (Direction face : Direction.values()) {
            Direction.Axis axis = face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            Direction step = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
            BlockPos neighbour = CENTRE.relative(step.getOpposite());
            place(helper, neighbour, face, axis);
            BlockPos support = CENTRE.relative(face.getOpposite());
            helper.setBlock(support, Blocks.STONE);
            var block = ModBlocks.CARGO_RAIL.get();
            var aboveSupport = new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(CENTRE),
                Direction.NORTH, new ItemStack(ModItems.CARGO_RAIL.get()), face);
            BlockState aligned = block.getStateForPlacement(aboveSupport);
            helper.assertTrue(aligned != null && aligned.getValue(CargoRailBlock.AXIS) == axis
                && aligned.getValue(CargoRailBlock.FACING) == face, "Placement failed to align on " + face);

            var extendingEnd = new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(CENTRE),
                Direction.NORTH, new ItemStack(ModItems.CARGO_RAIL.get()), step);
            BlockState extended = block.getStateForPlacement(extendingEnd);
            helper.assertTrue(extended != null && extended.getValue(CargoRailBlock.FACING) == face
                && extended.getValue(CargoRailBlock.AXIS) == axis, "Extending an end changed mounting plane on " + face);
            helper.assertTrue(!aligned.hasBlockEntity(), "Track cells must remain ordinary unticked blocks");
            var bounds = aligned.getCollisionShape(helper.getLevel(), helper.absolutePos(CENTRE)).bounds();
            Direction.Axis normal = face.getAxis();
            double min = normal.choose(bounds.minX, bounds.minY, bounds.minZ);
            double max = normal.choose(bounds.maxX, bounds.maxY, bounds.maxZ);
            boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            helper.assertTrue(Math.abs(max - min - 3.0 / 16) < 1.0E-9
                && Math.abs(positive ? min : max - 1) < 1.0E-9,
                "Rail collision must be three pixels thick against its support on " + face);
            var bumper = ModBlocks.CARGO_RAIL_STOP.get();
            var bumperContext = new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(CENTRE),
                Direction.NORTH, new ItemStack(ModItems.CARGO_RAIL_STOP.get()), step);
            BlockState stop = bumper.getStateForPlacement(bumperContext);
            helper.assertTrue(stop != null && stop.getValue(CargoRailBlock.AXIS) == axis
                && stop.getValue(CargoRailBlock.FACING) == face, "Bumper failed to align on " + face);
            var stopBounds = stop.getCollisionShape(helper.getLevel(), helper.absolutePos(CENTRE)).bounds();
            helper.assertTrue(stopBounds.minX == 0 && stopBounds.minY == 0 && stopBounds.minZ == 0
                && stopBounds.maxX == 1 && stopBounds.maxY == 1 && stopBounds.maxZ == 1,
                "Bumper must retain full-cube entity collision on " + face);
            helper.assertTrue(!stop.hasBlockEntity() && !stop.hasProperty(CargoRailBlock.POWERED)
                && !stop.isSignalSource() && !stop.isRedstoneConductor(helper.getLevel(), helper.absolutePos(CENTRE)),
                "Bumper must be a passive, non-conducting block");
            helper.setBlock(neighbour, stop);
            BlockState railByStop = block.getStateForPlacement(aboveSupport);
            helper.assertTrue(railByStop != null && railByStop.getValue(CargoRailBlock.AXIS) == axis,
                "Rail failed to align to an existing bumper on " + face);
            helper.setBlock(neighbour, Blocks.AIR);
            helper.setBlock(neighbour.relative(face.getOpposite()), Blocks.AIR);
            helper.setBlock(support, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "sable_straight_rail_capture", setupTicks = 5, timeoutTicks = 100)
    public static void trolleyCapturesPoweredMiddleLocksAndReleases(GameTestHelper helper) {
        for (int offset = -2; offset <= 2; offset++) place(helper, CENTRE.east(offset), Direction.UP, Direction.Axis.X);
        var container = SubLevelContainer.getContainer(helper.getLevel());
        var body = SableTestHelper.spawnSubLevel(container,
            SableTestHelper.absolutePosition(helper,
                new Vector3d(4.5, 2.875, 4.5)), accessor -> accessor.setBlock(BlockPos.ZERO,
                ModBlocks.CARGO_RAIL_INTERFACE.get().defaultBlockState()
                    .setValue(CargoRailInterfaceBlock.FACING, Direction.DOWN)
                    .setValue(CargoRailInterfaceBlock.AXIS, Direction.Axis.X),
                Block.UPDATE_ALL));
        BlockPos trolleyPos = body.getPlot().getCenterBlock();
        var captureTrace = new java.util.ArrayList<String>();
        helper.runAtTickTime(2, () -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            helper.assertTrue(!StraightRailTrolleys.attached(trolley),
                "Inactive rail must not capture a new trolley");
            helper.setBlock(CENTRE.north(), Blocks.REDSTONE_BLOCK);
        });
        helper.startSequence().thenExecute(() -> {
            var trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            var anchor = StraightRailGeometry.global(body, StraightRailGeometry.trolleyAnchor(trolley));
            var expected = new StraightRailTrolleys.Target(helper.absolutePos(CENTRE),
                StraightRailGeometry.WORLD, Direction.Axis.X, Direction.UP);
            double distance = StraightRailGeometry.project(expected, null, anchor).distance();
            helper.assertTrue(distance < .001,
                "Native physics fixture was not initially aligned with its rail: distance=" + distance
                    + "; check the test-grid origin before changing capture rules");
        }).thenWaitUntil(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            if (captureTrace.size() < 24) {
                var anchor = StraightRailGeometry.global(body, StraightRailGeometry.trolleyAnchor(trolley));
                var expected = new StraightRailTrolleys.Target(helper.absolutePos(CENTRE),
                    StraightRailGeometry.WORLD, Direction.Axis.X, Direction.UP);
                var hit = StraightRailGeometry.project(expected, null, anchor);
                var handle = container.physicsSystem().getPhysicsHandle(body);
                captureTrace.add("tick=" + helper.getTick() + ", anchor=" + anchor
                    + ", distance=" + hit.distance() + ", compatible=" + StraightRailGeometry.compatible(trolley, body, hit)
                    + ", safeVelocity=" + StraightRailGeometry.safeVelocity(helper.getLevel(), body, trolley, hit)
                    + ", native=" + (handle != null && handle.isValid())
                    + ", attached=" + StraightRailTrolleys.attached(trolley)
                    + ", powered=" + helper.getBlockState(CENTRE).getValue(CargoRailBlock.POWERED));
            }
            helper.assertTrue(StraightRailTrolleys.sliding(trolley),
                "Powered middle rail failed to capture and align the trolley; initial samples: " + captureTrace);
            BlockPos rail = trolley.savedTarget().pos();
            BlockPos centre = helper.absolutePos(CENTRE);
            helper.assertTrue(Math.abs(rail.getX() - centre.getX()) < 2 && rail.getY() == centre.getY()
                && rail.getZ() == centre.getZ(), "Middle capture used an endpoint: " + rail);
        }).thenExecute(() -> {
            // Inspect native velocity directly, isolating drag from contact/constraint impulses.
            assertDampedVelocity(helper, body, 1.5, .05, 1, 1.275);
            assertDampedVelocity(helper, body, -1.5, .025, 2, -1.275);
            assertDampedVelocity(helper, body, .049, .05, 1, 0);
            helper.setBlock(CENTRE.north(), Blocks.AIR);
        })
        .thenWaitUntil(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            helper.assertTrue(StraightRailTrolleys.attached(trolley)
                && !StraightRailTrolleys.sliding(trolley),
                "An attached trolley must lock when power is removed");
        }).thenExecute(() -> helper.setBlock(CENTRE.north(), Blocks.REDSTONE_BLOCK))
        .thenWaitUntil(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            helper.assertTrue(StraightRailTrolleys.sliding(trolley),
                "Restoring track power failed to unlock the trolley");
        }).thenExecute(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            var saved = trolley.saveWithFullMetadata(helper.getLevel().registryAccess());
            trolley.onChunkUnloaded();
            helper.getLevel().removeBlockEntity(trolleyPos);
            var restored = new CargoRailTrolleyBlockEntity(trolleyPos, helper.getLevel().getBlockState(trolleyPos));
            restored.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.getLevel().setBlockEntity(restored);
            restored.onLoad();
        }).thenWaitUntil(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            helper.assertTrue(StraightRailTrolleys.sliding(trolley),
                "Reloading a saved trolley failed to restore its attachment");
        }).thenExecute(() -> {
            CargoRailTrolleyBlockEntity trolley = (CargoRailTrolleyBlockEntity) helper.getLevel().getBlockEntity(trolleyPos);
            helper.getLevel().removeBlock(trolleyPos, false);
            helper.assertTrue(!StraightRailTrolleys.attached(trolley)
                && trolley.savedTarget() == null, "Trolley removal left a connection or saved target");
            SableTestHelper.removeSubLevel(container, body);
        }).thenSucceed();
    }

    private static void assertDampedVelocity(GameTestHelper helper,
            ServerSubLevel body,
            double initialSpeed, double timeStep, int steps, double expectedSpeed) {
        var physics = SubLevelContainer.getContainer(helper.getLevel()).physicsSystem();
        var pipeline = physics.getPipeline();
        pipeline.resetVelocity(body);
        pipeline.addLinearAndAngularVelocity(body, new Vector3d(initialSpeed, 0, 0), new Vector3d());
        for (int i = 0; i < steps; i++) {
            StraightRailTrolleys.beforePhysics(
                new ForgeSablePrePhysicsTickEvent(physics, timeStep));
        }
        double speed = pipeline.getLinearVelocity(body, new Vector3d()).x;
        helper.assertTrue(Math.abs(speed - expectedSpeed) < .001,
            "Unexpected axial damping: expected " + expectedSpeed + ", got " + speed);
        pipeline.resetVelocity(body);
    }

    private static void place(GameTestHelper helper, BlockPos pos, Direction face, Direction.Axis axis) {
        helper.setBlock(pos.relative(face.getOpposite()), Blocks.STONE);
        helper.setBlock(pos, ModBlocks.CARGO_RAIL.get().defaultBlockState()
            .setValue(CargoRailBlock.FACING, face).setValue(CargoRailBlock.AXIS, axis));
    }

    private static void assertPower(GameTestHelper helper, BlockPos pos, boolean powered) {
        helper.assertTrue(helper.getBlockState(pos).getValue(CargoRailBlock.POWERED) == powered,
            "Unexpected rail power at " + pos + "; expected " + powered);
    }
}
