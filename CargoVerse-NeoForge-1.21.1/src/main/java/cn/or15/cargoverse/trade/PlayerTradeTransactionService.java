package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative validation and mutation for player trade transfers. */
public final class PlayerTradeTransactionService {
    private static final String REASON =
        "message.cargoverse.player_trade_point.reason.";

    private PlayerTradeTransactionService() {}

    public static Preview preview(ServerPlayer player, PlayerTradePointBlockEntity core,
                                  PlayerCargoTerminalBlockEntity terminal,String good,int requested) {
        if(player==null) return Preview.EMPTY;
        return project(player.serverLevel(),player,core,terminal,good,requested);
    }
    public static Preview previewDisplay(ServerLevel level,PlayerTradePointBlockEntity core,
                                         PlayerCargoTerminalBlockEntity terminal,String good,int requested) {
        return project(level,null,core,terminal,good,requested);
    }
    private static Preview project(ServerLevel level,ServerPlayer player,PlayerTradePointBlockEntity core,
                                   PlayerCargoTerminalBlockEntity terminal,String requestedGood,int requested) {
        if(level==null || core==null || terminal==null || terminal.core()!=core || !core.isAvailable()) return Preview.EMPTY;
        var asset=player==null?detectedContainer(level,terminal):nearbyContainer(level,terminal,player);
        if(asset==null) return Preview.EMPTY;
        boolean unloading=terminal.locatorType()==CargoLocatorType.UNLOADING;
        if(asset.hasCargo() && !asset.load().isInvalid()) ItemCargoLoads.option(asset.load());
        String goodId=unloading && asset.hasCargo()?asset.load().goodId():ItemCargoKey.normalize(requestedGood);
        terminal.inventory().refreshVaultStock();
        var listing=terminal.inventory().listing(goodId);
        var good=CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(goodId)).orElse(null);
        var measure=asset.hasCargo() && !asset.load().isInvalid()?asset.load().content().measure()
            :good==null?cn.or15.cargoverse.cargo.content.CargoMeasure.ITEMS:good.measure();
        int current=asset.hasCargo()?asset.load().units():0;
        int capacity=asset.hasCargo()?asset.load().capacityIn(asset.container()):CargoLoadingRules.equipment(asset).capacityFor(goodId);
        String reason=player==null?(!asset.isActive() || asset.isInvalid() || asset.load().isInvalid()?"invalid":null):validateCommon(core,asset,player);
        if(reason==null && (requested<=0 || requested>1_000_000)) reason="invalid_amount";
        if(reason==null && listing==null) reason="not_listed";
        if(reason==null && good==null) reason="unknown_good";
        if(reason==null && (unloading?!listing.purchasesEnabled():!listing.salesEnabled())) reason=unloading?"purchases_disabled":"sales_disabled";
        if(reason==null && unloading && !asset.hasCargo()) reason="empty";
        if(reason==null && !unloading) reason=CargoLoadingRules.loadingReason(asset,goodId);
        int available=unloading?current:listing==null?0:listing.sellableUnits();
        int space=unloading?good==null?0:terminal.inventory().insertableWarehouseItems(good.identity(),Integer.MAX_VALUE):Math.max(0,capacity-current);
        int amount=0;
        if(reason==null) {
            try { amount=measure.transferableAmount(requested,available,space); }
            catch(ArithmeticException invalid) { reason="invalid_amount"; }
            if(reason==null && amount<=0) reason=unloading?(space<=0?"stock_full":"empty"):(available<=0?"stock_empty":"overload");
        }
        int price=0;
        if(reason==null) {
            try { price=measure.priceFor(amount,unloading?listing.purchasePrice():listing.salePrice()); }
            catch(ArithmeticException invalid) { reason="invalid_amount"; }
        }
        if(reason==null && player!=null) {
            if(unloading) {
                if(core.walletBalance()<price) reason="point_funds_low";
                else if(!CurrencyService.canCredit(player,CurrencyService.DEFAULT_CURRENCY_ID,price)) reason="wallet_full";
            } else {
                if(CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)<price) reason="insufficient_funds";
                else if(!core.canCreditWallet(price)) reason="point_wallet_full";
            }
        }
        return new Preview(asset,goodId,current,capacity,listing==null?0:listing.units(),1,price,reason==null,reason==null?"":reason,amount);
    }

    public static Result transact(ServerPlayer player,
                                  PlayerTradePointBlockEntity core,
                                  PlayerCargoTerminalBlockEntity terminal,
                                  String goodId, int units) {
        if (!(player.level() instanceof ServerLevel level)) return failure("not_found");
        return CargoTradeSerialExecutor.execute(level, () -> {
            core.refreshVaultStock();
            CargoLocatorType locatorType = terminal.locatorType();
            Preview preview = preview(player, core, terminal, goodId, units);
            if (!preview.allowed()) return failure(preview.reason());
            return locatorType == CargoLocatorType.LOADING
                ? load(player, level, core, terminal.inventory(), preview, preview.amount())
                : unload(player, level, core, terminal.inventory(), preview, preview.amount());
        });
    }

    static Result load(ServerPlayer player, ServerLevel level,
                               PlayerTradePointBlockEntity core,
                               cn.or15.cargoverse.playertrade.PlayerTradeInventory inventory, Preview preview, int units) {
        CargoContainerInstance asset = preview.container();
        ResourceLocation goodId = ResourceLocation.tryParse(preview.goodId());
        var data = CargoDataReloadListener.INSTANCE.get();
        ItemCargoOption good = data.good(goodId).orElse(null);
        ResourceLocation containerId = ResourceLocation.tryParse(
            asset.containerDefinitionId());
        CargoContainerDefinition container = data.container(containerId).orElse(null);
        if (good == null || container == null) return failure("unknown_good");
        int price = preview.price();
        CurrencyService.PaymentResult payment = CurrencyService.take(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (payment != null && !payment.success()) return failure("insufficient_funds");
        long previousBalance = core.walletBalance();
        cn.or15.cargoverse.playertrade.VaultItemTransfer.Receipt transfer = null;
        try {
            if (!core.creditWallet(price)) {
                if (payment != null) payment.receipt().refund();
                return failure("point_wallet_full");
            }
            CargoContainerInstance updated = CargoLoadAssembler.append(
                level, asset, container, good, units,
                CurrencyService.DEFAULT_CURRENCY_ID, price, level.getGameTime());
            transfer = inventory.transferVaultItems(good.identity(), units, false);
            CargoInstanceRepository.get(level).save(updated);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            core.recordTrade(price, price, units);
            if (payment != null) payment.receipt().complete();
            transfer.complete();
            return success("loaded", units, price);
        } catch (RuntimeException exception) {
            if(!(exception instanceof cn.or15.cargoverse.playertrade.TunnelPathUnavailableException))cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Player cargo transfer failed at {}",inventory.getBlockPos(),exception);
            core.debitWallet(core.walletBalance() - previousBalance);
            if (payment != null) payment.receipt().refund();
            if (transfer != null) transfer.rollback();
            core.refreshVaultStock();
            CargoInstanceRepository.get(level).save(asset);
            return failure(exception instanceof cn.or15.cargoverse.playertrade.TunnelPathUnavailableException?"logistics_unavailable":"transaction_failed");
        }
    }

    static Result unload(ServerPlayer player, ServerLevel level,
                                 PlayerTradePointBlockEntity core,
                                 cn.or15.cargoverse.playertrade.PlayerTradeInventory inventory, Preview preview, int units) {
        CargoContainerInstance asset = preview.container();
        CargoLoad loaded = asset.load();
        int price = preview.price();
        long previousBalance = core.walletBalance();
        cn.or15.cargoverse.playertrade.VaultItemTransfer.Receipt transfer = null;
        CurrencyService.CreditResult credit = CurrencyService.credit(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (credit != null && !credit.success()) return failure("wallet_full");
        try {
            if (!core.debitWallet(price)) {
                if (credit != null) credit.receipt().refund();
                return failure("point_funds_low");
            }
            CargoContainerInstance updated = asset.withLoad(
                CargoLoadMutation.remove(loaded, units));
            transfer = inventory.transferVaultItems(ItemCargoLoads.identity(loaded), units, true);
            CargoInstanceRepository.get(level).save(updated);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            core.recordTrade(price, -price, units);
            if (credit != null) credit.receipt().complete();
            transfer.complete();
            return success("unloaded", units, price);
        } catch (RuntimeException exception) {
            if(!(exception instanceof cn.or15.cargoverse.playertrade.TunnelPathUnavailableException))cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Player cargo transfer failed at {}",inventory.getBlockPos(),exception);
            core.creditWallet(previousBalance - core.walletBalance());
            if (credit != null) credit.receipt().refund();
            if (transfer != null) transfer.rollback();
            core.refreshVaultStock();
            CargoInstanceRepository.get(level).save(asset);
            return failure(exception instanceof cn.or15.cargoverse.playertrade.TunnelPathUnavailableException?"logistics_unavailable":"transaction_failed");
        }
    }

    private static String validateCommon(PlayerTradePointBlockEntity core,
                                         CargoContainerInstance asset,
                                         ServerPlayer player) {
        if (!core.isOperational()) return "closed";
        if (!asset.ownerId().equals(player.getUUID())) return "not_owner";
        if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) return "invalid";
        return null;
    }

    private static CargoContainerInstance nearbyContainer(ServerLevel level,
        PlayerCargoTerminalBlockEntity terminal,
        ServerPlayer player) {
        CargoContainerInstance container = detectedContainer(level, terminal);
        return container != null && container.ownerId().equals(player.getUUID())
            ? container : null;
    }

    /** The only physical cargo recognized in the terminal detection volume. */
    public static CargoContainerInstance detectedContainer(
        ServerLevel level, PlayerCargoTerminalBlockEntity terminal) {
        var selected = terminal.selectedContainer(level);
        return selected == null ? null : CargoInstanceRepository.get(level).findById(selected.containerId());
    }

    private static Result success(String action, int units, int price) {
        return new Result(true, Component.translatable(
            "message.cargoverse.player_trade_point." + action, units, price));
    }
    private static Result failure(String reason) {
        return new Result(false, Component.translatable(REASON + reason));
    }

    public record Preview(CargoContainerInstance container, String goodId,
                          int containerUnits, int containerCapacity,
                          int stock, double stockFillRatio, int price,
                          boolean allowed, String reason, int amount) {
        public Preview(CargoContainerInstance container,String goodId,int containerUnits,int containerCapacity,int stock,double stockFillRatio,int price,boolean allowed,String reason) {
            this(container,goodId,containerUnits,containerCapacity,stock,stockFillRatio,price,allowed,reason,0);
        }
        public static final Preview EMPTY = new Preview(null, "", 0, 0, 0,
            1.0D, 0, false, "not_found");
    }
    public record Result(boolean success, Component message) {}
}
