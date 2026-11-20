package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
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

    @GameTest(template="rail_empty", timeoutTicks=80, batch="logistics_multi_terminal")
    public static void sameCoreOwnsMultipleEndpointsWithoutRequiringTheirAreas(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = (PlayerTradePointBlockEntity)place(helper, ModBlocks.PLAYER_TRADE_POINT.get(), new BlockPos(2, 1, 2));
        core.setOwner(UUID.randomUUID(), "MultiTerminalOwner");
        var types = List.of(ModBlocks.PLAYER_CONTAINER_LOADER.get(), ModBlocks.PLAYER_CARGO_UNLOADER.get(),
            ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        var endpoints = new java.util.ArrayList<BlockEntity>();
        for (int row = 0; row < types.size(); row++) for (int column = 0; column < 2; column++) {
            var pos = row == 2 ? new BlockPos(2, 1, 8 + column * 6) : new BlockPos(8 + column * 6, 1, 2 + row * 6);
            endpoints.add(place(helper, types.get(row), pos));
        }
        for (var endpoint : endpoints) helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(endpoint, core), "Same-type endpoint rejected: " + endpoint.getBlockPos());
        for (var type : List.of(PlayerTradePointComponentType.LOADER, PlayerTradePointComponentType.UNLOADER,
            PlayerTradePointComponentType.INFORMATION_CABINET)) {
            helper.assertTrue(core.componentPositions(type).size() == 2 && core.componentPosition(type) == null
                && type.readiness().present(core.readinessMask()), "Core retained singleton routing: " + type);
        }
        helper.assertTrue(core.connectionTargets().size() == 6 && core.hasOwner(), "Missing local areas invalidated core ownership");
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
