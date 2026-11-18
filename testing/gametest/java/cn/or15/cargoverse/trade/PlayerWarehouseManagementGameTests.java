package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class PlayerWarehouseManagementGameTests {
    @GameTest(template="rail_empty", timeoutTicks=45, batch="warehouse_management")
    public static void courierLoadsUnlistedNativeItemsWhileClosedAndUnloadsWithoutMoney(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        BlockPos terminalPos = helper.absolutePos(new BlockPos(2, 1, 6));
        var block = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(terminalPos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, terminalPos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var terminal = (PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(terminalPos);
        var owner = FakePlayerFactory.get(level, new GameProfile(setup.core().ownerId(), "WarehouseOwner"));
        var manager = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WarehouseManager"));
        var stranger = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WarehouseGuest"));
        setup.core().addManager(manager.getUUID(), "WarehouseManager");
        for (var player : List.of(owner, manager, stranger)) player.setPos(Vec3.atCenterOf(terminalPos));
        var corner = terminal.markerGroundPosition();
        for (var pos : List.of(corner.east(4), corner.south(4), corner.east(4).south(4)))
            level.setBlock(pos, ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, terminalPos) == PlayerTradeAreaFormationService.Result.SUCCESS, "Warehouse own area did not form");
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(terminal, setup.core()), "Warehouse did not bind");
        var secondPos = helper.absolutePos(new BlockPos(10, 1, 6));
        level.setBlock(secondPos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, secondPos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var second = (PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(secondPos);
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(second, setup.core()), "Second warehouse did not bind");
        var secondCorner = second.markerGroundPosition();
        for (var pos : List.of(secondCorner.east(4), secondCorner.south(4), secondCorner.east(4).south(4)))
            level.setBlock(pos, ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level, secondPos) == PlayerTradeAreaFormationService.Result.SUCCESS, "Second management area did not form");
        helper.assertTrue(terminal.worldUiTargetSnapshot().requireSurface("settings") != null,
            "Warehouse SET surface was not available through its controller");
        helper.runAfterDelay(4, () -> {
            var core = setup.core();
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), core), "Vault receiver did not bind");
            var inv = setup.vault().getInventoryOfBlock();
            inv.setStackInSlot(0, new ItemStack(Items.BREAD, 10));
            inv.setStackInSlot(1, new ItemStack(Items.CARROT, 8));
            for(int slot=2;slot<7;slot++) inv.setStackInSlot(slot,new ItemStack(Items.WHEAT,64));
            inv.setStackInSlot(7,new ItemStack(Items.WHEAT,4));
            core.refreshVaultStock();
            var data = CargoDataReloadListener.INSTANCE.get();
            var definition = data.container(ResourceLocation.parse("cargoverse:spl/courier_mc_s")).orElseThrow();
            var equipment = new CargoContainerSnapshot(definition.displayName(), "", definition.template().toString(),
                definition.manufacturer().toString(), "S", 1, 50, 16,
                definition.allowedCargoClasses().stream().map(CargoClass::id).toList(), List.of(), "", 0);
            var repository = CargoInstanceRepository.get(level);
            long id = repository.allocateId();
            BlockPos loading = corner.east(2).south(2);
            var asset = new CargoContainerInstance(id, core.ownerId(), "management", definition.id().toString(),
                equipment, CargoLoad.EMPTY, new CargoPhysicalState(level.dimension().location().toString(), "", "",
                -1, "", loading, 1, 1, 1, 1), "active", "", 0, 0, terminalPos);
            repository.save(asset);
            var selected = PlayerWarehouseManagementService.select(level, terminal, false, 0);
            helper.assertTrue(selected.container() != null && PlayerWarehouseManagementService.select(level, second, false, 0).container() == null,
                "Warehouse detected cargo from another terminal's region");
            helper.assertTrue(selected.count() == 3 && !core.isOperational()
                && core.listingSnapshot().stream().noneMatch(PlayerTradeListing::salesEnabled),
                "Closed/unlisted stock was filtered from management candidates");
            helper.assertTrue(core.listingSnapshot().isEmpty(),
                "Public loading exposed unlisted stock");
            var wheat = data.good(ResourceLocation.parse("minecraft:wheat")).orElseThrow();
            // Quotation prices and listing switches do not constrain free management transfers.
            terminal.inventory().configureWarehouseItemOffer(wheat.identity(),
                new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(8, 9, true, true));
            terminal.changeWarehouseCargo(owner, 1);
            terminal.changeWarehouseCargo(owner, 1);
            terminal.setWarehouseRequestedUnits(owner, 5);
            helper.assertTrue(!terminal.toggleWarehouseMode(stranger)
                && !terminal.setWarehouseRequestedUnits(stranger, 2)
                && !terminal.executeWarehouseTransfer(stranger, false), "Guest acquired management access");
            helper.assertTrue(!terminal.executeWarehouseTransfer(owner, true), "Inactive mode button executed");
            helper.assertTrue(terminal.executeWarehouseTransfer(owner, false), "Courier failed to load actual wheat");
            var loaded = repository.findById(id);
            helper.assertTrue(loaded.load().units() == 320 && ItemCargoLoads.identity(loaded.load()).itemId().equals(ResourceLocation.parse("minecraft:wheat"))
                && terminal.inventory().listing(wheat.id().toString()).units() == 4,
                "Native items/count diverged");
            helper.assertTrue(core.walletBalance() == 0 && core.totalTradeValue() == 0 && core.totalCargoThroughput() == 0
                && owner.getInventory().isEmpty(), "Management transfer charged money or recorded public trade");
            repository.save(loaded.withPhysical(new CargoPhysicalState(level.dimension().location().toString(), "", "",
                -1, "", corner.east(12), 1, 1, 1, 1)));
            var absentLoad = PlayerWarehouseManagementService.preview(level, terminal, false, 0, 1);
            helper.assertTrue(!absentLoad.containerPresent() && absentLoad.selectionCount() == 3,
                "Management no-container loading page hid existing stock");
            repository.save(loaded);
            helper.assertTrue(terminal.openSettings(manager) && !new cn.or15.cargoverse.menu.PlayerTradeInventoryMenu(72,manager.getInventory(),terminal).canEditOffers(), "Warehouse manager did not receive a read-only inventory editor");
            helper.assertTrue(terminal.toggleWarehouseMode(manager), "Manager could not switch mode");
            terminal.setWarehouseRequestedUnits(manager, 2);
            helper.assertTrue(terminal.executeWarehouseTransfer(manager, true), "Manager failed to unload owner's cargo");
            helper.assertTrue(repository.findById(id).load().units() == 192 && terminal.inventory().listing(wheat.id().toString()).units() == 132,
                "Management unload did not conserve exact counts");
            helper.assertTrue(PlayerWarehouseManagementService.preview(level, terminal, true, 0, 1).selectionCount() == 1,
                "Unloading showed goods outside the detected container");
            for (int i=0; i<inv.getSlots(); i++) inv.setStackInSlot(i, new ItemStack(Items.STONE, 64));
            core.refreshVaultStock();
            helper.assertTrue(!terminal.executeWarehouseTransfer(owner, true)
                && repository.findById(id).load().units() == 192, "Full vault consumed cargo");
            terminal.inventory().configureWarehouseItemOffer(data.good(ResourceLocation.parse("minecraft:wheat")).orElseThrow().identity(),
                new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(3, 4, true, true));
            var savedOffers = core.saveWithoutMetadata(level.registryAccess()).getCompound("TradeOffers");
            var member = PlayerWarehouseTerminalBlock.Part.TOP_FRONT_RIGHT.position(terminalPos, net.minecraft.core.Direction.NORTH);
            level.removeBlock(member, false);
            PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(level.getBlockEntity(terminalPos) == null
                && core.componentPositions(PlayerTradePointComponentType.INVENTORY_TERMINAL).equals(List.of(secondPos))
                && second.core() == core && second.isAreaUsable()
                && savedOffers.equals(core.saveWithoutMetadata(level.registryAccess()).getCompound("TradeOffers"))
                && inv.getStackInSlot(0).is(Items.STONE), "Removing warehouse deleted core offers/vault or left a ghost terminal");
            helper.succeed();
        });
    }
    private PlayerWarehouseManagementGameTests() {}
}
