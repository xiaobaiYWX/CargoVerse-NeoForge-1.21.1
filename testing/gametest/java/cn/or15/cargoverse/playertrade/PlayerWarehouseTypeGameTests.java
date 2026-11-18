package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real-world regression for persisted warehouse routing and authority checks. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PlayerWarehouseTypeGameTests {
    @GameTest(template="rail_empty", templateNamespace="cargoverse", timeoutTicks=45)
    public static void selectedTypePersistsAndNeverRoutesReservedTypesIntoTheVault(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 6));
        var block = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var terminal = (PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(terminal, setup.core()), "Terminal did not bind");
        var owner = FakePlayerFactory.get(level, new GameProfile(setup.core().ownerId(), "WarehouseTypeOwner"));
        var manager = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WarehouseTypeManager"));
        setup.core().addManager(manager.getUUID(), "WarehouseTypeManager");
        owner.setPos(pos.getCenter()); manager.setPos(pos.getCenter());
        var menu = new PlayerTradeInventoryMenu(17, owner.getInventory(), terminal);
        helper.assertTrue(menu.stillValid(owner), "Owner menu invalid");
        helper.assertTrue(terminal.warehouseType() == PlayerWarehouseType.SOLID, "Default was not solid");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), setup.core()), "Receiver did not bind");
            setup.vault().getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 10));
            setup.core().refreshVaultStock();
            menu.broadcastChanges();
            helper.assertTrue(menu.warehouseConnected(PlayerWarehouseType.SOLID), "Connected vault not reported");
            for (var type : PlayerWarehouseType.values()) {
                if (type == PlayerWarehouseType.SOLID) continue;
                helper.assertTrue(terminal.selectWarehouse(manager, type), "Authorized manager could not select the local warehouse type");
                menu.selectWarehouse(owner, type);
                helper.assertTrue(terminal.warehouseType() == type && menu.warehouseType() == type, "Selection not acknowledged");
                helper.assertTrue(!menu.vaultAvailable() && !menu.editingSolidWarehouse()
                    && !menu.warehouseConnected(type) && menu.warehouseConnected(PlayerWarehouseType.SOLID), "Connection mask followed selection instead of actual binding");
                var preview = terminal.warehouseTransfer();
                helper.assertTrue(preview.cargoGoodId().isEmpty() && !preview.transferAllowed()
                    && preview.reason().equals("warehouse_disconnected"), "Reserved surface exposed item stock");
                helper.assertTrue(!terminal.changeWarehouseCargo(owner, 1)
                    && !terminal.setWarehouseRequestedUnits(owner, 5)
                    && !terminal.executeWarehouseTransfer(owner, false), "Reserved warehouse allowed a solid operation");
                var saved = terminal.saveWithoutMetadata(level.registryAccess());
                terminal.loadWithComponents(saved, level.registryAccess());
                helper.assertTrue(terminal.warehouseType() == type
                    && terminal.getUpdateTag(level.registryAccess()).getString("WarehouseType").equals(type.id()), "Selection did not survive persistence or surface sync");
                var reopened = new PlayerTradeInventoryMenu(18, owner.getInventory(), terminal);
                helper.assertTrue(reopened.warehouseType() == type, "Reopening reset terminal selection");
            }
            helper.assertTrue(setup.vault().getInventoryOfBlock().getStackInSlot(0).getCount() == 10, "Switching consumed stock");
            menu.selectWarehouse(owner, PlayerWarehouseType.SOLID);
            helper.assertTrue(menu.vaultAvailable() && menu.editingSolidWarehouse()
                && terminal.warehouseTransfer().selectionCount() == 1, "Switching back did not restore solid choices");
            PlayerTradeLogisticsTestFixture.disconnect(terminal);
            helper.assertTrue(menu.stillValid(owner), "Independent inventory editor became invalid after unbinding");
            menu.selectWarehouse(owner, PlayerWarehouseType.LIVING);
            helper.assertTrue(terminal.warehouseType() == PlayerWarehouseType.LIVING, "Unbound local editor lost warehouse selection");
            helper.succeed();
        });
    }
    private PlayerWarehouseTypeGameTests() {}
}
