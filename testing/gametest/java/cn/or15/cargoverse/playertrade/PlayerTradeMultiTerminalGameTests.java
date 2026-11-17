package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics")
@PrefixGameTestTemplate(false)
public final class PlayerTradeMultiTerminalGameTests {
    private static BlockEntity place(GameTestHelper helper, Block block, BlockPos local) {
        var pos = helper.absolutePos(local);
        var state = block.defaultBlockState();
        helper.getLevel().setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(helper.getLevel(), pos, state, null, ItemStack.EMPTY);
        return helper.getLevel().getBlockEntity(pos);
    }

    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void warehouseGreenAreaUsesGroundAnchorAndCleansUpInEveryFacing(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(12, 1, 12));
        var block = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        for (var facing : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(PlayerWarehouseTerminalBlock.FACING, facing);
            level.setBlock(root, state, Block.UPDATE_ALL);
            block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
            var terminal = (PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(root);
            var corner = terminal.markerGroundPosition();
            var mast = PlayerWarehouseTerminalBlock.Part.MAST.position(root, facing);
            var rods = List.of(corner.relative(facing.getClockWise(), 4), corner.relative(facing.getOpposite(), 4),
                corner.relative(facing.getClockWise(), 4).relative(facing.getOpposite(), 4));
            for (var pos : rods) level.setBlock(pos, ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(rods.getFirst(), ModBlocks.PLAYER_BIOLOGICAL_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(PlayerTradeAreaFormationService.form(level, mast) != PlayerTradeAreaFormationService.Result.SUCCESS, "Mixed colors formed a management area");
            level.setBlock(rods.getFirst(), ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(PlayerTradeAreaFormationService.form(level, rods.getFirst()) == PlayerTradeAreaFormationService.Result.SUCCESS,
                "Green rod did not discover warehouse corner: " + facing);
            helper.assertTrue(terminal.isAreaUsable() && mast.below(2).equals(corner)
                && terminal.areaBounds().minY == root.getY(), "Visual height leaked into management bounds");
            for (var pos : rods) helper.assertTrue(((PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos)).terminal() == terminal
                && !PlayerTradeLogisticsEndpoints.accepts(level.getBlockState(pos)), "Management rod gained independent network identity");
            var id = terminal.areaId();
            var saved = terminal.saveWithoutMetadata(level.registryAccess());
            terminal.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(terminal.isAreaUsable() && id.equals(terminal.areaId()), "Management area did not survive persistence");
            level.removeBlock(mast, false);
            helper.assertTrue(level.getBlockEntity(root) == null && !PlayerTradeAreaSavedData.get(level).contains(id), "Warehouse teardown retained area");
            for (var pos : rods) {
                helper.assertTrue(!((PlayerTradeAreaMarkerBlockEntity)level.getBlockEntity(pos)).isFormed(), "Warehouse teardown retained rod membership");
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=80, batch="logistics_multi_terminal")
    public static void sameCoreOwnsMultipleEndpointsWithoutRequiringTheirAreas(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = (PlayerTradePointBlockEntity)place(helper, ModBlocks.PLAYER_TRADE_POINT.get(), new BlockPos(2, 1, 2));
        core.setOwner(UUID.randomUUID(), "MultiTerminalOwner");
        var types = List.of(ModBlocks.PLAYER_CONTAINER_LOADER.get(), ModBlocks.PLAYER_CARGO_UNLOADER.get(),
            ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get(), ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        var endpoints = new java.util.ArrayList<BlockEntity>();
        for (int row = 0; row < types.size(); row++) for (int column = 0; column < 2; column++) {
            var pos = row == 3 ? new BlockPos(2, 1, 8 + column * 6) : new BlockPos(8 + column * 6, 1, 2 + row * 6);
            endpoints.add(place(helper, types.get(row), pos));
        }
        for (var endpoint : endpoints) helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(endpoint, core), "Same-type endpoint rejected: " + endpoint.getBlockPos());
        for (var type : List.of(PlayerTradePointComponentType.LOADER, PlayerTradePointComponentType.UNLOADER,
            PlayerTradePointComponentType.INVENTORY_TERMINAL, PlayerTradePointComponentType.INFORMATION_CABINET)) {
            helper.assertTrue(core.componentPositions(type).size() == 2 && core.componentPosition(type) == null
                && type.readiness().present(core.readinessMask()), "Core retained singleton routing: " + type);
        }
        helper.assertTrue(core.connectionTargets().size() == 8 && core.isOpen(), "Missing local areas prevented network activation");
        var saved = core.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(saved.getCompound("Components").getLongArray("loader").length == 2
            && !core.getUpdateTag(level.registryAccess()).contains("Components"), "Endpoint sets not persisted or leaked into live summaries");
        core.loadWithComponents(saved, level.registryAccess());
        helper.assertTrue(core.componentPositions(PlayerTradePointComponentType.LOADER).size() == 2, "Reload discarded endpoint addresses");
        var removed = endpoints.getFirst();
        PlayerTradeLogisticsTestFixture.disconnect(removed);
        helper.assertTrue(!core.isBoundComponent(PlayerTradePointComponentType.LOADER, removed.getBlockPos()), "Cut endpoint retained authority");
        for (var endpoint : endpoints.subList(1, endpoints.size())) {
            var component = (PlayerTradePointBoundComponent)endpoint;
            helper.assertTrue(core.isBoundComponent(component.componentType(), endpoint.getBlockPos()), "Cut endpoint disabled a different endpoint");
        }
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(removed, core), "Detached endpoint did not rejoin");
        helper.succeed();
    }
}
