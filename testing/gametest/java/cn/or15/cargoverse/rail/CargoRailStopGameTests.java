package cn.or15.cargoverse.rail;

import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class CargoRailStopGameTests {
    private CargoRailStopGameTests() {}

    @GameTest(template = "rail_empty", batch = "rail_stop_limits", timeoutTicks = 40)
    public static void limitsFollowOnlyAlignedUnbrokenRailsOnEveryMountingFace(GameTestHelper helper) {
        BlockPos centre = helper.absolutePos(new BlockPos(4, 4, 4));
        for (Direction face : Direction.values()) {
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis == face.getAxis()) continue;
                Direction step = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                for (int i = -2; i <= 2; i++) {
                    BlockPos pos = centre.relative(step, i);
                    helper.getLevel().setBlockAndUpdate(pos.relative(face.getOpposite()), Blocks.STONE.defaultBlockState());
                    var block = Math.abs(i) == 2 ? ModBlocks.CARGO_RAIL_STOP.get() : ModBlocks.CARGO_RAIL.get();
                    helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState()
                        .setValue(CargoRailBlock.FACING, face).setValue(CargoRailBlock.AXIS, axis));
                }
                var target = new StraightRailTrolleys.Target(centre, StraightRailGeometry.WORLD, axis, face);
                Vector3d origin = StraightRailGeometry.railOrigin(target).fma(.2, StraightRailGeometry.axis(axis));
                helper.assertTrue(Math.abs(StraightRailGeometry.stopLimit(helper.getLevel(), target, null, origin, 1) - 1.29) < 1.0E-8
                    && Math.abs(StraightRailGeometry.stopLimit(helper.getLevel(), target, null, origin, -1) + 1.69) < 1.0E-8,
                    "Bumper bounds must use the fixed joint origin, axis and mounting face: " + face + "/" + axis);
                var bumper = helper.getLevel().getBlockState(centre.relative(step, 2));
                helper.getLevel().setBlockAndUpdate(centre.relative(step, 2), bumper.setValue(CargoRailBlock.FACING, face.getOpposite()));
                helper.assertTrue(StraightRailGeometry.stopLimit(helper.getLevel(), target, null, origin, 1) == 1.0E9,
                    "A bumper on another mounting face must not limit this rail");
                helper.getLevel().setBlockAndUpdate(centre.relative(step, 2), bumper);
                helper.getLevel().removeBlock(centre.relative(step), false);
                helper.assertTrue(StraightRailGeometry.stopLimit(helper.getLevel(), target, null, origin, 1) == 1.0E9,
                    "A disconnected bumper must not limit this rail");
                helper.getLevel().removeBlock(centre.relative(step.getOpposite(), 2), false);
                helper.assertTrue(StraightRailGeometry.stopLimit(helper.getLevel(), target, null, origin, -1) == -1.0E9,
                    "Removing a bumper must clear its limit");
                for (int i = -2; i <= 2; i++) {
                    BlockPos pos = centre.relative(step, i);
                    helper.getLevel().removeBlock(pos, false);
                    helper.getLevel().removeBlock(pos.relative(face.getOpposite()), false);
                }
            }
        }
        helper.succeed();
    }
}
