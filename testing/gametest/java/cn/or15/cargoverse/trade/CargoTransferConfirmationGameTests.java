package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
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
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class CargoTransferConfirmationGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "player_transfer_confirmation")
    public static void playerLoadingRequiresConfirmationAndCancelReplayAndChangesAreSafe(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var core = setup.core();
        var loader = (PlayerCargoTerminalBlockEntity) place(helper, ModBlocks.PLAYER_CONTAINER_LOADER.get(), new BlockPos(7, 1, 0));
        var unloader = (PlayerCargoTerminalBlockEntity) place(helper, ModBlocks.PLAYER_CARGO_UNLOADER.get(), new BlockPos(7, 1, 8));
        var cabinet = (PlayerTradePointAuxiliaryBlockEntity) place(helper, ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get(), new BlockPos(1, 1, 18));
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(loader, core) && cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(unloader, core) && cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(cabinet, core), "Terminal binding failed");
        bindArea(helper, core, false, new BlockPos(8, 1, 1));
        bindArea(helper, core, true, new BlockPos(8, 1, 9));
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), core), "Vault binding failed");
            var inv = setup.vault().getInventoryOfBlock();
            inv.setStackInSlot(0, new ItemStack(Items.BREAD, 30));
            core.refreshVaultStock();
            var data = CargoDataReloadListener.INSTANCE.get();
            var good = data.good(ResourceLocation.parse("minecraft:bread")).orElseThrow();
            loader.inventory().configureWarehouseItemOffer(good.identity(), new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(1, 2, true, true));
            var bank = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(bank, 100);
            core.installSettlementUnit(bank);
            helper.assertTrue(core.isAvailable(), "Ready trade point could not open: " + core.readinessMask());
            var player = FakePlayerFactory.get(level, new GameProfile(core.ownerId(), "ConfirmOwner"));
            var pos = loader.getBlockPos();
            player.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
            var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(wallet, 1000);
            player.getInventory().setItem(0, wallet);
            var definition = data.container(ResourceLocation.parse("cargoverse:spl/courier_mc_s")).orElseThrow();
            var equipment = new CargoContainerSnapshot(definition.displayName(), "", definition.template().toString(),
                definition.manufacturer().toString(), "S", 1, 50, 16,
                definition.allowedCargoClasses().stream().map(CargoClass::id).toList(), List.of(), "", 0);
            var repository = CargoInstanceRepository.get(level);
            long id = repository.allocateId();
            var asset = new CargoContainerInstance(id, player.getUUID(), "confirmation", definition.id().toString(),
                equipment, CargoLoad.EMPTY, new CargoPhysicalState(level.dimension().location().toString(), "", "",
                -1, "", helper.absolutePos(new BlockPos(10, 1, 3)), 1, 1, 1, 1), "active", "", 0, 0, pos);
            repository.save(asset);
            loader.setRequestedUnits(5);
            helper.assertTrue(!loader.loaderDisplay().hasContainer() && !loader.executeTransaction(player),
                "The terminal or confirmation lever selected cargo before a manual scan");
            helper.assertTrue(loader.scanContainer() && loader.loaderDisplay().containerId() == id,
                "Manual scan did not select the cargo");
            helper.assertTrue(loader.executeTransaction(player), "Loader did not open confirmation");
            var cancelled = CargoTransferTestAccess.pendingToken(player);
            helper.assertTrue(!CargoTransferOrderService.availableForImmediateTransfer(level, id), "Management could bypass a pending confirmation: "+PlayerTradeTransactionService.preview(player,core,loader,good.id().toString(),5));
            helper.assertTrue(cancelled != null && !repository.findById(id).hasCargo()
                && inv.getStackInSlot(0).getCount() == 30, "Opening confirmation already moved stock");
            var preview = CargoTransferPreviewService.create(player, level, CargoTransferOrderDraft.forSelection(
                cn.or15.cargoverse.network.CargoTransferOrderPacket.Operation.LOAD, pos,
                core.tradePointId().toString(), id, good.id().toString(), 5));
            var packet = preview.packet(pos, cancelled, cn.or15.cargoverse.network.CargoTransferOrderPacket.Phase.PREVIEW);
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            try {
                cn.or15.cargoverse.network.CargoTransferOrderPacket.STREAM_CODEC.encode(wire, packet);
                var decoded = cn.or15.cargoverse.network.CargoTransferOrderPacket.STREAM_CODEC.decode(wire);
                helper.assertTrue(decoded.thirdMetric() == cn.or15.cargoverse.network.CargoTransferOrderPacket.Metric.PLAYER_STOCK
                    && decoded.thirdCurrent() == 30 && decoded.thirdDelta() == -30 && decoded.walletDelta() == -1 && decoded.operationStep()==64
                    && decoded.marketModifier() == 0 && decoded.signedModifier() == 0 && wire.readableBytes() == 0,
                    "Player confirmation stock/money or unavailable modifiers did not round-trip");
            } finally { wire.release(); }
            CargoTransferOrderService.cancel(player, cancelled);
            helper.assertTrue(CargoTransferOrderService.availableForImmediateTransfer(level, id), "Cancellation leaked cargo occupancy");
            CargoTransferOrderService.confirm(player, pos, cancelled);
            helper.assertTrue(!repository.findById(id).hasCargo() && core.walletBalance() == 100,
                "Cancelled confirmation executed");
            helper.assertTrue(loader.executeTransaction(player), "Cancelled claim was not released");
            var token = CargoTransferTestAccess.pendingToken(player);
            var stranger = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ConfirmStranger"));
            CargoTransferOrderService.cancel(stranger, token);
            CargoTransferOrderService.confirm(stranger, pos, token);
            helper.assertTrue(token.equals(CargoTransferTestAccess.pendingToken(player)), "Another player cancelled owner's token");
            loader.inventory().configureWarehouseItemOffer(good.identity(), new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(1, 3, true, true));
            CargoTransferOrderService.confirm(player, pos, token);
            helper.assertTrue(!repository.findById(id).hasCargo(), "Changed price committed without renewed confirmation");
            CargoTransferOrderService.confirm(player, pos, token);
            helper.assertTrue(repository.findById(id).load().units() == 30 && inv.getStackInSlot(0).isEmpty()
                && core.walletBalance() == 102
                && CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID) == 998,
                "Confirmed owner transaction did not settle exact stock and money");
            helper.assertTrue(CargoTransferTestAccess.pendingToken(player) == null, "Committed token remained usable");
            CargoTransferOrderService.confirm(player, pos, token);
            helper.assertTrue(repository.findById(id).load().units() == 30 && core.walletBalance() == 102, "Replay charged or loaded twice");
            inv.setStackInSlot(0,new ItemStack(Items.BREAD,30)); core.refreshVaultStock();
            helper.assertTrue(loader.executeTransaction(player), "Second preview failed");
            var invalid = CargoTransferTestAccess.pendingToken(player);
            var loaded = repository.findById(id);
            repository.save(loaded.withPhysical(new CargoPhysicalState(level.dimension().location().toString(), "", "",
                -1, "", helper.absolutePos(new BlockPos(30, 1, 30)), 1, 1, 1, 1)));
            CargoTransferOrderService.confirm(player, pos, invalid);
            helper.assertTrue(CargoTransferTestAccess.pendingToken(player) == null && repository.findById(id).load().units() == 30,
                "Missing cargo left confirmation pending or changed stock");
            repository.save(loaded);
            loader.refreshDisplay();
            helper.assertTrue(!loader.loaderDisplay().hasContainer() && !loader.executeTransaction(player),
                "Cargo was picked up again after leaving the area");
            helper.assertTrue(loader.scanContainer(), "Rescan was rejected");
            helper.assertTrue(loader.executeTransaction(player), "Released failed claim could not be reused");
            invalid = CargoTransferTestAccess.pendingToken(player);
            loader.unbind();
            CargoTransferOrderService.confirm(player, pos, invalid);
            helper.assertTrue(CargoTransferTestAccess.pendingToken(player) == null && repository.findById(id).load().units() == 30,
                "Unbound terminal kept pending work or modified cargo");
            helper.succeed();
        });
    }

    private static net.minecraft.world.level.block.entity.BlockEntity place(GameTestHelper helper, Block block, BlockPos local) {
        var level = helper.getLevel(); var pos = helper.absolutePos(local); var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        return level.getBlockEntity(pos);
    }

    static void bindArea(GameTestHelper helper, PlayerTradePointBlockEntity core, boolean unloading, BlockPos origin) {
        var level = helper.getLevel();
        var component = unloading ? PlayerTradePointComponentType.UNLOADER : PlayerTradePointComponentType.LOADER;
        var terminalPos = core.componentPosition(component);
        if (terminalPos == null) {
            terminalPos = helper.absolutePos(origin.west().north());
            var terminalBlock = unloading ? ModBlocks.PLAYER_CARGO_UNLOADER.get() : ModBlocks.PLAYER_CONTAINER_LOADER.get();
            level.setBlock(terminalPos, terminalBlock.defaultBlockState(), Block.UPDATE_ALL);
            terminalBlock.setPlacedBy(level, terminalPos, terminalBlock.defaultBlockState(), null, ItemStack.EMPTY);
            helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(level.getBlockEntity(terminalPos), core), "Main terminal did not bind");
        }
        var terminal = (PlayerCargoTerminalBlockEntity)level.getBlockEntity(terminalPos);
        helper.assertTrue(terminal.isAreaUsable() && terminal.areaBounds().getXsize()==16
            && terminal.areaBounds().getZsize()==16,"Fixed transfer area was not available");
    }
    private CargoTransferConfirmationGameTests() {}
}
