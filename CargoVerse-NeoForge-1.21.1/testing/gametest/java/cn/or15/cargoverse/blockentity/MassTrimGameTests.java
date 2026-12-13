package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.physics.MassTrimSettings;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import com.simibubi.create.foundation.utility.BlockHelper;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class MassTrimGameTests {
    private static final BlockPos TRIM = new BlockPos(4, 2, 4);
    private MassTrimGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "mass_trim_properties")
    public static void allFacingsHaveTheirExactSableMassAtEveryPower(GameTestHelper helper) {
        var block = ModBlocks.MASS_TRIM_BLOCK.get();
        var state = block.defaultBlockState();
        helper.assertTrue(state.getValue(MassTrimBlock.FACING) == Direction.NORTH, "Default model orientation changed");
        helper.assertTrue(state.getValue(MassTrimBlock.MASS) == 0, "Default state is not massless");
        for (Direction looking : Direction.Plane.HORIZONTAL) {
            var context = new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(TRIM),
                looking, new ItemStack(block), Direction.UP);
            var placed = block.getStateForPlacement(context);
            helper.assertTrue(placed != null && placed.getValue(MassTrimBlock.FACING) == looking.getOpposite(),
                "Trim block did not face the player looking " + looking);
        }
        helper.setBlock(TRIM, state);
        for (var powered : block.getStateDefinition().getPossibleStates()) {
            int expectedMass = powered.getValue(MassTrimBlock.MASS);
            Direction facing = powered.getValue(MassTrimBlock.FACING);
            double mass = PhysicsBlockPropertyHelper.getMass(helper.getLevel(), helper.absolutePos(TRIM), powered);
            helper.assertTrue(mass == expectedMass, "Facing " + facing + " has incorrect Sable mass: " + mass);
            helper.assertTrue(Block.isShapeFullBlock(
                powered.getCollisionShape(helper.getLevel(), helper.absolutePos(TRIM))),
                "Trim block must keep its full-cube collision at every signal");
            helper.assertTrue(!powered.canOcclude(), "Open model must not hide adjacent block faces");
            for (Direction direction : Direction.values()) {
                helper.assertTrue(powered.getSignal(helper.getLevel(), helper.absolutePos(TRIM), direction) == 0,
                    "Trim block emits a redstone signal");
                helper.assertTrue(powered.canRedstoneConnectTo(helper.getLevel(), helper.absolutePos(TRIM), direction),
                    "Redstone wire cannot connect to trim block");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "mass_trim_redstone")
    public static void analogInputTracksAllLevelsAndUsesTheStrongestNeighbor(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(TRIM, ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState().setValue(MassTrimBlock.FACING, Direction.EAST));
        var target = helper.absolutePos(TRIM);
        var source = target.east();
        level.setBlock(source.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source, Blocks.REDSTONE_WIRE.defaultBlockState(), Block.UPDATE_ALL);
        for (int power = 0; power <= 15; power++) {
            wire(helper, source, power);
            helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == power,
                "Analog input did not update trim power to " + power);
        }
        wire(helper, source, 4);
        var other = target.west();
        level.setBlock(other.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(other, Blocks.REDSTONE_WIRE.defaultBlockState(), Block.UPDATE_ALL);
        wire(helper, source, 4);
        wire(helper, other, 11);
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 11, "Inputs are not combined by maximum");
        wire(helper, other, 0);
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 4, "Lower remaining input was lost");
        wire(helper, source, 0);
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 0, "Trim mass latched after losing input");
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.FACING) == Direction.EAST,
            "Changing power changed the trim block facing");
        var trim = (MassTrimBlockEntity) level.getBlockEntity(target);
        trim.setSettings(new MassTrimSettings(0, 10, 50, 150));
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 50, "Editing didn't apply the new minimum");
        wire(helper, source, 3);
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 80, "Signal 3 didn't map to 80 Kpg");
        wire(helper, source, 15);
        helper.assertTrue(level.getBlockState(target).getValue(MassTrimBlock.MASS) == 150, "Mapping didn't saturate at the configured maximum");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "mass_trim_placement")
    public static void placementAndDisconnectionWorkFromEverySide(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TRIM);
        var state = ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState();
        for (Direction direction : Direction.values()) {
            level.setBlock(pos.relative(direction), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            helper.assertTrue(level.getBlockState(pos).getValue(MassTrimBlock.MASS) == 15,
                "Placement missed powered neighbor on " + direction);
            level.removeBlock(pos.relative(direction), false);
            helper.assertTrue(level.getBlockState(pos).getValue(MassTrimBlock.MASS) == 0,
                "Disconnecting neighbor did not restore zero on " + direction);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "mass_trim_schematic")
    public static void schematicRestoresConfigurationAndUsesDestinationPower(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = helper.absolutePos(TRIM);
        var target = source.south(2);
        var block = ModBlocks.MASS_TRIM_BLOCK.get();
        helper.setBlock(TRIM, block.defaultBlockState().setValue(MassTrimBlock.FACING, Direction.EAST));
        level.setBlock(source.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var settings = new MassTrimSettings(0, 15, 40, 100);
        ((MassTrimBlockEntity) level.getBlockEntity(source)).setSettings(settings);
        var state = level.getBlockState(source);
        var data = BlockHelper.prepareBlockEntityData(level, state, level.getBlockEntity(source));
        helper.assertTrue(data != null && settings.save().equals(data.getCompound("MassMapping")),
            "Create discarded the mass trim mapping");
        BlockHelper.placeSchematicBlock(level, state.rotate(Rotation.CLOCKWISE_90), target, new ItemStack(block), data);
        helper.runAfterDelay(2, () -> {
            var placed = (MassTrimBlockEntity) level.getBlockEntity(target);
            helper.assertTrue(placed.settings().equals(settings), "Printed mapping was reset");
            var printed = level.getBlockState(target);
            helper.assertTrue(printed.getValue(MassTrimBlock.FACING) == Direction.SOUTH, "Printed facing did not rotate");
            helper.assertTrue(printed.getValue(MassTrimBlock.MASS) == 40, "Printed trim inherited the source signal or used defaults");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "navigation_schematic")
    public static void schematicKeepsNavigationPidSettings(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = helper.absolutePos(TRIM);
        var block = ModBlocks.NAVIGATION_GUIDE.get();
        helper.setBlock(TRIM, block);
        var guide = (NavigationGuideBlockEntity) level.getBlockEntity(source);
        var settings = new NavigationPidSettings(0.1, 0.2, 0.3, 4);
        guide.setPidSettings(settings);
        guide.setDestination(GlobalPos.of(level.dimension(), source));
        var state = level.getBlockState(source);
        var data = BlockHelper.prepareBlockEntityData(level, state, guide);
        helper.assertTrue(data != null && data.getCompound("PidSettings").equals(settings.toTag())
            && !data.contains("Destination"), "Schematic lost PID settings or copied the world destination");
        helper.succeed();
    }

    private static void wire(GameTestHelper helper, BlockPos source, int power) {
        // Hold a known wire signal synchronously, before vanilla's scheduled circuit recomputation.
        var state = Blocks.REDSTONE_WIRE.defaultBlockState()
            .setValue(RedStoneWireBlock.NORTH, RedstoneSide.SIDE).setValue(RedStoneWireBlock.SOUTH, RedstoneSide.SIDE)
            .setValue(RedStoneWireBlock.EAST, RedstoneSide.SIDE).setValue(RedStoneWireBlock.WEST, RedstoneSide.SIDE)
            .setValue(RedStoneWireBlock.POWER, power);
        helper.getLevel().setBlock(source, state, Block.UPDATE_CLIENTS);
        helper.getLevel().neighborChanged(helper.absolutePos(TRIM), Blocks.REDSTONE_WIRE, source);
    }
}
