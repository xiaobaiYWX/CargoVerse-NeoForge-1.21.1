package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real-world regression for warehouse routing and menu-local selection. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PlayerWarehouseTypeGameTests {
    @GameTest(template="rail_empty", templateNamespace="cargoverse", timeoutTicks=45)
    public static void selectedTypeIsLocalToTheMenuAndOnlyShowsMatchingStock(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 6));
        var block = ModBlocks.PLAYER_CONTAINER_LOADER.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var terminal = (PlayerCargoTerminalBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(terminal, setup.core()), "Terminal did not bind");
        var owner = FakePlayerFactory.get(level, new GameProfile(setup.core().ownerId(), "WarehouseTypeOwner"));
        owner.setPos(pos.getCenter());
        var menu = new PlayerTradeInventoryMenu(17, owner.getInventory(), terminal);
        helper.assertTrue(menu.stillValid(owner), "Owner menu invalid");
        helper.assertTrue(menu.warehouseType() == PlayerWarehouseType.SOLID, "Default was not solid");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), setup.core()), "Receiver did not bind");
            setup.vault().getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 10));
            setup.core().refreshVaultStock();
            menu.broadcastChanges();
            helper.assertTrue(menu.warehouseConnected(PlayerWarehouseType.SOLID), "Connected vault not reported");
            for (var type : PlayerWarehouseType.values()) {
                if (type == PlayerWarehouseType.SOLID) continue;
                menu.selectWarehouse(owner, type);
                helper.assertTrue(menu.warehouseType() == type && menu.rows().isEmpty(), "Disconnected warehouse exposed solid stock");
                helper.assertTrue(!menu.warehouseConnected(type) && menu.warehouseConnected(PlayerWarehouseType.SOLID),
                    "Connection mask followed the selected tab");
                var reopened = new PlayerTradeInventoryMenu(18, owner.getInventory(), terminal);
                helper.assertTrue(reopened.warehouseType() == PlayerWarehouseType.SOLID, "A separate menu inherited the selection");
            }
            menu.selectWarehouse(owner, PlayerWarehouseType.SOLID);
            helper.assertTrue(menu.rows().stream().anyMatch(row -> row.units() == 10), "Switching back did not restore solid choices");
            helper.assertTrue(setup.vault().getInventoryOfBlock().getStackInSlot(0).getCount() == 10, "Switching consumed stock");
            helper.succeed();
        });
    }
    private PlayerWarehouseTypeGameTests() {}
}
