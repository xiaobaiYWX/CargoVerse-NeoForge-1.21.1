package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics")
@PrefixGameTestTemplate(false)
public final class PlayerTradeTerminalAreaGameTests {
    private static PlayerCargoTerminalBlockEntity terminal(GameTestHelper helper, BlockPos root, Direction facing, boolean unloading) {
        var level = helper.getLevel();
        var block = unloading ? ModBlocks.PLAYER_CARGO_UNLOADER.get() : ModBlocks.PLAYER_CONTAINER_LOADER.get();
        var state = block.defaultBlockState().setValue(PlayerCargoTerminalBlock.FACING, facing);
        level.setBlock(root, state, Block.UPDATE_ALL); block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        return (PlayerCargoTerminalBlockEntity)level.getBlockEntity(root);
    }
    private static List<BlockPos> rods(GameTestHelper helper, PlayerCargoTerminalBlockEntity terminal, int side) {
        var facing = terminal.getBlockState().getValue(PlayerCargoTerminalBlock.FACING);
        var main = terminal.markerGroundPosition();
        var a = main.relative(facing.getClockWise(), side); var b = main.relative(facing.getOpposite(), side);
        var positions = List.of(a, b, a.relative(facing.getOpposite(), side));
        var block = terminal.areaType() == PlayerTradeAreaType.LOADING ? ModBlocks.PLAYER_LOADING_AREA_MARKER.get() : ModBlocks.PLAYER_UNLOADING_AREA_MARKER.get();
        for (var pos : positions) helper.getLevel().setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        return positions;
    }
    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void allTerminalFacingsFormFromGroundWhileRotorLivesTwoBlocksAbove(GameTestHelper helper) {
        var level = helper.getLevel(); var root = helper.absolutePos(new BlockPos(12, 1, 12));
        for (boolean unloading : List.of(false, true)) for (var facing : Direction.Plane.HORIZONTAL) {
            var terminal = terminal(helper, root, facing, unloading);
            var rods = rods(helper, terminal, 4);
            var mast = PlayerCargoTerminalBlock.Part.MAST.position(root, facing);
            helper.assertTrue(PlayerTradeAreaFormationService.form(level, mast) == PlayerTradeAreaFormationService.Result.SUCCESS, "Mast + three rods did not form: " + facing);
            helper.assertTrue(terminal.isAreaUsable() && terminal.areaBounds().minY == root.getY()
                && terminal.areaBounds().maxY == root.getY() + 2, "Visual mast height leaked into area coordinates");
            helper.assertTrue(terminal.areaCorners()[0].equals(mast.below(2)), "Main corner was not projected onto the base plane");
            for (var pos : rods) {
                var marker = (PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos);
                helper.assertTrue(marker.isFormed() && marker.terminalPosition().equals(root) && marker.areaId().equals(terminal.areaId()), "Rod lost its main terminal");
                for (var direction : Direction.values()) helper.assertTrue(!PlayerTradeLogisticsEndpoints.connects(marker.getBlockState(), direction), "Passive rod became a network inlet");
                helper.assertTrue(PlayerTradeLogisticsEndpoints.resolve(level, pos) == null, "Passive rod resolved as a logistics endpoint");
            }
            var id = terminal.areaId();
            level.removeBlock(rods.getFirst(), false);
            helper.assertTrue(!terminal.isAreaFormed() && !PlayerTradeAreaSavedData.get(level).contains(id), "Removing rod retained a ghost area");
            for (var pos : rods) level.removeBlock(pos, false);
            rods = rods(helper, terminal, 4);
            helper.assertTrue(PlayerTradeAreaFormationService.form(level, root) == PlayerTradeAreaFormationService.Result.SUCCESS, "Area did not reform from terminal body");
            id = terminal.areaId();
            level.removeBlock(mast, false);
            helper.assertTrue(level.getBlockEntity(root) == null && !PlayerTradeAreaSavedData.get(level).contains(id), "Terminal teardown retained area");
            for (var pos : rods) {
                helper.assertTrue(!((PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos)).isFormed(), "Surviving rod retained membership");
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=50)
    public static void fourStandaloneRodsCannotFormOrBindAndWrongTypesCannotCompleteTerminal(GameTestHelper helper) {
        var level = helper.getLevel(); var first = helper.absolutePos(new BlockPos(3, 1, 3));
        var marker = ModBlocks.PLAYER_LOADING_AREA_MARKER.get();
        helper.assertTrue(!PlayerTradeLogisticsEndpoints.accepts(marker.defaultBlockState())
            && !PlayerTradeLogisticsEndpoints.accepts(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState()),
            "Passive markers or tunnels were classified as functional endpoints");
        var corners = List.of(first, first.east(4), first.south(4), first.east(4).south(4));
        for (var pos : corners) level.setBlock(pos, marker.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, first) == PlayerTradeAreaFormationService.Result.REQUIRES_TERMINAL,
            "Four standalone rods still formed an independent area");
        for (var pos : corners) level.removeBlock(pos, false);
        var terminal = terminal(helper, helper.absolutePos(new BlockPos(10, 1, 10)), Direction.NORTH, false);
        var rods = rods(helper, terminal, 4);
        level.setBlock(rods.getFirst(), ModBlocks.PLAYER_UNLOADING_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, terminal.getBlockPos()) != PlayerTradeAreaFormationService.Result.SUCCESS, "Mixed marker types formed");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=70)
    public static void areaOwnershipFollowsMainTerminalAndDisconnectOnlyPausesItsUse(GameTestHelper helper) {
        var level = helper.getLevel(); var corePos = helper.absolutePos(new BlockPos(2, 1, 2));
        var coreBlock = ModBlocks.PLAYER_TRADE_POINT.get();
        level.setBlock(corePos, coreBlock.defaultBlockState(), Block.UPDATE_ALL);
        coreBlock.setPlacedBy(level, corePos, coreBlock.defaultBlockState(), null, ItemStack.EMPTY);
        var core = (PlayerTradePointBlockEntity)level.getBlockEntity(corePos); core.setOwner(UUID.randomUUID(), "MainMarkerOwner");
        var terminal = terminal(helper, helper.absolutePos(new BlockPos(9, 1, 9)), Direction.NORTH, false);
        var rods = rods(helper, terminal, 4);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, rods.getFirst()) == PlayerTradeAreaFormationService.Result.SUCCESS, "Rod scan did not discover main terminal");
        helper.assertTrue(terminal.operationArea() == null, "Unbound terminal supplied a usable operation area");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(terminal, core), "Main terminal did not attach to core");
            helper.assertTrue(core.operationArea(PlayerTradeAreaType.LOADING) == terminal
                && core.connectionTargets().equals(java.util.List.of(terminal.getBlockPos()))
                && PlayerTradePointReadiness.LOADING_AREA.present(core.readinessMask()), "Area retained independent endpoint identity or lost derived readiness");
            for (var pos : rods) helper.assertTrue(core.ownerId().equals(((PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos)).ownerId()), "Rod owner did not follow terminal");
            var id = terminal.areaId();
            PlayerTradeLogisticsTestFixture.disconnect(terminal);
            helper.assertTrue(terminal.isAreaFormed() && terminal.areaId().equals(id)
                && core.operationArea(PlayerTradeAreaType.LOADING) == null, "Network cut destroyed geometry or retained usable area");
            helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(terminal, core) && terminal.operationArea() == terminal, "Reconnected main terminal did not restore area");
            level.removeBlockEntity(rods.getFirst()); // special deletion bypassing marker.onRemove
            PlayerTradeAreaFormationService.reconcile(terminal);
            helper.assertTrue(!terminal.isAreaFormed() && !PlayerTradeAreaSavedData.get(level).contains(id), "Missing loaded rod retained a usable/registered area");
            helper.succeed();
        });
    }
    private PlayerTradeTerminalAreaGameTests() {}
    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void persistedMembershipSurvivesLoadOrderAndForcedControllerDeletionDoesNotReserveGhostArea(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(10, 1, 10));
        var terminal = terminal(helper, root, Direction.NORTH, false);
        var rods = rods(helper, terminal, 4);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, root) == PlayerTradeAreaFormationService.Result.SUCCESS, "Area fixture failed");
        var id = terminal.areaId();
        var saved = PlayerTradeAreaSavedData.get(level).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        var restored = PlayerTradeAreaSavedData.load(saved, level.registryAccess()).entry(id);
        helper.assertTrue(restored != null && restored.terminal().equals(root)
            && java.util.Arrays.equals(restored.corners(), terminal.areaCorners()), "Saved area lost its actual main terminal");
        var members = rods.stream().map(pos -> (PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos)).toList();
        for (var marker : members) {
            var tag = marker.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(tag.hasUUID("AreaId") && tag.contains("Terminal")
                && !tag.contains("TradePointId") && !tag.contains("OwnerId"), "Passive rod persisted independent ownership");
            level.removeBlockEntity(marker.getBlockPos());
        }
        terminal.onLoad();
        helper.assertTrue(terminal.isAreaFormed(), "Terminal onLoad dissolved peers not inserted yet");
        for (var marker : members) { marker.clearRemoved(); level.setBlockEntity(marker); marker.onLoad(); }
        helper.assertTrue(terminal.isAreaUsable(), "Deferred member validation did not restore area");
        level.removeBlockEntity(root); // external removal skips terminal.onRemove
        helper.assertTrue(!PlayerTradeAreaSavedData.get(level).overlaps(level, terminal.areaBounds())
            && !PlayerTradeAreaSavedData.get(level).contains(id), "Missing loaded controller retained overlap reservation");
        helper.assertTrue(members.stream().noneMatch(PlayerTradeAreaMarkerBlockEntity::isFormed), "Ghost cleanup retained passive membership");
        helper.succeed();
    }
}
