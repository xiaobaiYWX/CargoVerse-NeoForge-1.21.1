package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.rail.CargoRailPlacementPath;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailTypes.RailGroup;

/** Server-world regression coverage for rail lifecycle and incremental runtime state. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class CargoRailGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos FIRST = new BlockPos(2, 2, 4);
    private static final BlockPos SECOND = new BlockPos(6, 2, 4);

    private CargoRailGameTests() {
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void incrementalPathBuildsOneGroup(GameTestHelper helper) {
        RailFixture fixture = createStraightPath(helper);
        fixture.runtime().ensureGroups(helper.getLevel());

        helper.assertTrue(fixture.runtime().groupCount() == 1,
            "Expected exactly one runtime rail group");
        helper.assertTrue(fixture.runtime().groupForPath(fixture.path().id()) != null,
            "Incremental topology did not materialize the saved path");
        helper.assertTrue(fixture.runtime().captureEndpointCount() == 2,
            "A standalone path must expose two capture endpoints");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void removingPathDropsOnlyAffectedGroup(GameTestHelper helper) {
        RailFixture fixture = createStraightPath(helper);
        fixture.runtime().ensureGroups(helper.getLevel());
        CargoRailManager.clearNodePaths(helper.getLevel(), fixture.first().getBlockPos());
        fixture.runtime().ensureGroups(helper.getLevel());

        helper.assertTrue(fixture.runtime().groupCount() == 0,
            "Removed path remained in the runtime group index");
        helper.assertTrue(CargoRailPathSavedData.get(helper.getLevel()).pathsAtNode(
            fixture.first().getBlockPos()).isEmpty(), "Removed path remained in SavedData adjacency");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void groupPowerRequiresBothEndpoints(GameTestHelper helper) {
        RailFixture fixture = createStraightPath(helper);
        fixture.runtime().ensureGroups(helper.getLevel());
        RailGroup group = fixture.runtime().groupForPath(fixture.path().id());

        helper.setBlock(FIRST.south(), Blocks.REDSTONE_BLOCK);
        fixture.runtime().synchronizeGroupPower(helper.getLevel(), group);
        helper.assertTrue(!fixture.runtime().isGroupPowered(group),
            "One powered endpoint must not power the complete rail path");

        helper.setBlock(SECOND.south(), Blocks.REDSTONE_BLOCK);
        fixture.runtime().synchronizeGroupPower(helper.getLevel(), group);
        helper.assertTrue(fixture.runtime().isGroupPowered(group),
            "Both powered endpoints must power the complete rail path");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void incompatiblePersistentAttachmentIsDropped(GameTestHelper helper) {
        RailFixture fixture = createStraightPath(helper);
        ServerLevel level = helper.getLevel();
        fixture.runtime().ensureGroups(level);
        BlockPos relativeInterface = new BlockPos(4, 2, 7);
        helper.setBlock(relativeInterface, ModBlocks.CARGO_RAIL_INTERFACE.get().defaultBlockState());
        CargoRailBlockEntity interfaceEntity = helper.getBlockEntity(relativeInterface);
        CargoRailManager.register(level, interfaceEntity);
        BlockPos interfacePos = interfaceEntity.getBlockPos();
        CargoRailAttachmentSavedData saved = CargoRailAttachmentSavedData.get(level);
        saved.put(new CargoRailAttachmentSavedData.Attachment(
            UUID.randomUUID(), CargoRailConstants.STATIC_WORLD_ID, fixture.path().id(), interfacePos,
            fixture.first().getBlockPos(), Direction.Axis.Z
        ));

        fixture.runtime().restorePersistentAttachments(level, level.getGameTime());
        helper.assertTrue(saved.find(interfacePos) == null,
            "An attachment whose saved axis disagrees with its path must be removed");
        helper.succeed();
    }

    private static RailFixture createStraightPath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CargoRailManager.resetForTest(level);
        CargoRailBlockEntity first = placeRail(helper, FIRST);
        CargoRailBlockEntity second = placeRail(helper, SECOND);
        CargoRailPlacementPath placement = CargoRailPlacementPath.solve(
            first.getBlockPos(), Direction.Axis.X, Direction.UP,
            second.getBlockPos(), Direction.Axis.X, Direction.UP
        );
        helper.assertTrue(placement != null, "Failed to solve the straight rail fixture");
        CargoRailPathSavedData.Path path = CargoRailPathSavedData.get(level).add(
            first.getBlockPos(), Direction.UP, second.getBlockPos(), Direction.UP, placement
        );
        helper.assertTrue(path != null, "Failed to persist the straight rail fixture");
        first.setPath(path);
        second.setPath(path);
        CargoRailManager.register(level, first);
        CargoRailManager.register(level, second);
        return new RailFixture(first, second, path, CargoRailManager.runtimeForTest(level));
    }

    private static CargoRailBlockEntity placeRail(GameTestHelper helper, BlockPos relativePos) {
        helper.setBlock(relativePos.below(), Blocks.STONE);
        helper.setBlock(relativePos, ModBlocks.CARGO_RAIL.get().defaultBlockState()
            .setValue(CargoRailBlock.AXIS, Direction.Axis.X)
            .setValue(CargoRailBlock.FACING, Direction.UP));
        return helper.getBlockEntity(relativePos);
    }

    private record RailFixture(CargoRailBlockEntity first, CargoRailBlockEntity second,
                               CargoRailPathSavedData.Path path, CargoRailLevelRuntime runtime) {
    }
}
