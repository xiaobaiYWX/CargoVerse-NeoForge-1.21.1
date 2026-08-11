package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.HeavyDockingInterfacePartBlock;
import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** In-world coverage for Create gear input into the heavy docking interface. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class RotaryDockingGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos CONTROLLER = new BlockPos(4, 2, 4);

    private RotaryDockingGameTests() {
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 80)
    public static void sideCogDrivesEngagementStroke(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, ModBlocks.HEAVY_DOCKING_INTERFACE.get().defaultBlockState()
            .setValue(RotaryDockingConnectorBlock.FACING, Direction.EAST));
        helper.setBlock(CONTROLLER.east(),
            ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get().defaultBlockState()
                .setValue(HeavyDockingInterfacePartBlock.FACING, Direction.EAST));
        helper.setBlock(CONTROLLER.above(), AllBlocks.COGWHEEL.get().defaultBlockState()
            .setValue(CogWheelBlock.AXIS, Direction.Axis.X));
        helper.setBlock(CONTROLLER.above().west(),
            AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.EAST));

        helper.runAfterDelay(30, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(Math.abs(connector.getSpeed()) > 0.001F,
                "Create side cog did not propagate RPM into the heavy docking interface");
            helper.assertTrue(connector.engagementProgress() > 0.0D,
                "Heavy docking engagement did not integrate the received RPM");
            helper.assertTrue(connector.engagementProgress() < 1.0D,
                "Maximum RPM closed the interface before its search window elapsed");
            helper.succeed();
        });
    }
}
