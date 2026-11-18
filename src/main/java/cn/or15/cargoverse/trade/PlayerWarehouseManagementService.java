package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.VaultItemTransfer;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTransferSnapshot;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Free native-item transfers, intentionally separate from public trade and reward accounting. */
public final class PlayerWarehouseManagementService {
    private PlayerWarehouseManagementService() {}

    public static Selection select(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity terminal,
                                   boolean unloading, int preferredIndex) {
        var core = terminal == null ? null : cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);
        if (core == null || !core.isAvailable()) return new Selection(null, null, 0, 0);
        var area = terminal.operationArea();
        var asset = area == null ? null : CargoTerminalDetectionService.detect(level, area.areaBounds());
        var data = CargoDataReloadListener.INSTANCE.get();
        List<ItemCargoOption> choices;
        if (unloading) {
            choices = asset == null || !asset.hasCargo() || asset.load().isInvalid() || !(asset.load().content() instanceof cn.or15.cargoverse.cargo.item.ItemCargoLoad)
                ? List.of() : List.of(ItemCargoLoads.option(asset.load()));
        } else {
            choices = CargoDataReloadListener.INSTANCE.revision() == 0 ? List.of()
                : core.listingSnapshot().stream().filter(row -> row.units() > 0)
                .sorted(Comparator.comparing(PlayerTradeListing::cargoGoodId))
                .flatMap(row -> data.good(ResourceLocation.tryParse(row.cargoGoodId())).stream())
                .filter(good -> CargoLoadingRules.acceptsContainer(asset, good)).toList();
        }
        int index = choices.isEmpty() ? 0 : Math.floorMod(preferredIndex, choices.size());
        return new Selection(asset, choices.isEmpty() ? null : choices.get(index), index, choices.size());
    }

    public static PlayerWarehouseTransferSnapshot preview(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity terminal,
                                                           boolean unloading, int index, int count) {
        var core = terminal == null ? null : cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);
        var selection = select(level, terminal, unloading, index);
        var asset = selection.container();
        var good = selection.good();
        var row = core == null || good == null ? null : core.listing(good.id().toString());
        int units = asset == null || !asset.hasCargo() ? 0 : asset.load().units();
        int capacity = asset == null ? 0 : asset.hasCargo() && !asset.load().isInvalid()
            ? asset.load().capacityIn(asset.container())
            : good == null ? CargoLoadingRules.equipment(asset).capacity()
                : CargoLoadingRules.equipment(asset).capacityFor(good.transport());
        String reason = validate(level, core, asset, good, row, unloading, count, capacity);
        if (core != null && terminal.operationArea() == null) reason = "area_incomplete";
        int warehouseCapacity = row != null ? row.capacity() : core != null && good != null
            ? core.insertableWarehouseItems(good.identity(), Integer.MAX_VALUE) : 0;
        return new PlayerWarehouseTransferSnapshot(asset == null ? "" : asset.displayName(),
            good == null ? "" : good.id().toString(), good == null ? "" : good.displayName(),
            selection.index(), selection.count(), row == null ? 0 : row.units(), warehouseCapacity,
            units, capacity, count, unloading, asset != null, reason == null, reason == null ? "" : reason).withOperationStep(good==null?1:good.measure().transferStep());
    }

    private static String validate(ServerLevel level, cn.or15.cargoverse.playertrade.PlayerTradeContext core, CargoContainerInstance asset,
                                   ItemCargoOption good, PlayerTradeListing row, boolean unloading, int count, int capacity) {
        if (core == null || !core.isAvailable() || !core.vaultAvailable()) return "stock_full";
        if (asset == null) return "not_found";
        if (!asset.isActive() || asset.isInvalid() || asset.load().isInvalid()) return "invalid";
        if (good == null) return unloading ? "empty" : "stock_empty";
        if (count <= 0 || count > 1_000_000) return "invalid_amount";
        count=transferAmount(core,asset,good,unloading,count,capacity);
        if(count<=0) return unloading?"stock_full":"stock_empty";
        if (unloading) {
            if (asset.load().units() < count) return "invalid_amount";
            return core.insertableWarehouseItems(good.identity(), count) < count ? "stock_full" : null;
        }
        String loadingReason = CargoLoadingRules.loadingReason(asset, good.id().toString());
        if (loadingReason != null) return loadingReason;
        if (!CargoLoadingRules.acceptsCurrentLoad(asset.load().goodId(), asset.load().units(), good.id().toString()))
            return "other_cargo_loaded";
        if (row == null || row.units() < count) return "stock_empty";
        return asset.load().units() + (long) count > capacity ? "overload" : null;
    }

    private static int transferAmount(cn.or15.cargoverse.playertrade.PlayerTradeContext core,CargoContainerInstance asset,
                                      ItemCargoOption good,boolean unloading,int requested,int capacity) {
        var measure=asset.hasCargo()?asset.load().content().measure():good.measure();
        var row=core.listing(good.id().toString());
        int available=unloading?asset.load().units():row==null?0:row.units();
        int space=unloading?core.insertableWarehouseItems(good.identity(),Integer.MAX_VALUE)
            :Math.max(0,capacity-asset.load().units());
        return measure.transferableAmount(requested,available,space);
    }
    public static boolean execute(ServerPlayer player, PlayerTradePointAuxiliaryBlockEntity terminal) {
        if (player == null || terminal == null) return false;
        if(terminal.warehouseType()==cn.or15.cargoverse.playertrade.PlayerWarehouseType.LIVING) return LivingCargoService.warehouseExecute(player,terminal);
        if(terminal.warehouseType().cargoKind().isFluid()) return FluidCargoService.warehouseExecute(player,terminal);
        var level = player.serverLevel();
        return CargoTradeSerialExecutor.execute(level, () -> {
            var core = cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);
            if (!terminal.isWarehouseTerminal() || core == null || !terminal.isWorldUiStructureValid()
                || !terminal.requireWarehouseAccess(player)
                || player.distanceToSqr(terminal.getBlockPos().getCenter()) > 64.0D) return false;
            if (terminal.warehouseType() != cn.or15.cargoverse.playertrade.PlayerWarehouseType.SOLID)
                return reject(player, "warehouse_disconnected");
            core.refreshVaultStock();
            var preview = preview(level, terminal, terminal.warehouseUnloading(), terminal.warehouseCargoIndex(),
                (int) terminal.warehouseRequestedUnits());
            if (!preview.transferAllowed()) return reject(player, preview.reason());
            // Re-resolve the one detected box. Never choose a different owner's box behind it.
            var selection = select(level, terminal, preview.unloading(), preview.selectionIndex());
            var asset = selection.container();
            if (asset == null || !(asset.ownerId().equals(core.ownerId()) || asset.ownerId().equals(player.getUUID())))
                return reject(player, "not_owner");
            if (!CargoTransferOrderService.availableForImmediateTransfer(level, asset.containerId())) return reject(player, "asset_busy");
            return commit(level, core, asset, selection.good(), preview.unloading(), preview.requestedUnits(), player);
        });
    }

    static boolean commit(ServerLevel level, cn.or15.cargoverse.playertrade.PlayerTradeContext core, CargoContainerInstance asset,
                          ItemCargoOption good, boolean unloading, int count, ServerPlayer player) {
        int capacity=asset.hasCargo()?asset.load().capacityIn(asset.container()):CargoLoadingRules.equipment(asset).capacityFor(good.transport());
        count=transferAmount(core,asset,good,unloading,count,capacity);
        if(count<=0) return reject(player,unloading?"stock_full":"stock_empty");
        VaultItemTransfer.Receipt receipt = null;
        var repository = CargoInstanceRepository.get(level);
        try {
            var updated = unloading ? asset.withLoad(CargoLoadMutation.remove(asset.load(), count))
                : CargoLoadAssembler.append(level, asset, CargoDataReloadListener.INSTANCE.get()
                    .container(ResourceLocation.tryParse(asset.containerDefinitionId())).orElseThrow(), good, count,
                    cn.or15.cargoverse.currency.CurrencyService.DEFAULT_CURRENCY_ID, 0, level.getGameTime());
            receipt = core.transferVaultItems(good.identity(), count, unloading);
            repository.save(updated);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            core.refreshVaultStock();
            receipt.complete();
            return true;
        } catch (RuntimeException failure) {
            if (receipt != null) receipt.rollback();
            repository.save(asset);
            core.refreshVaultStock();
            return reject(player, failure instanceof cn.or15.cargoverse.playertrade.TunnelPathUnavailableException?"logistics_unavailable":"transaction_failed");
        }
    }
    private static boolean reject(ServerPlayer player, String reason) {
        if (player != null) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
            "message.cargoverse.player_trade_point.reason." + reason), true);
        return false;
    }
    public record Selection(CargoContainerInstance container, ItemCargoOption good, int index, int count) {}
}
