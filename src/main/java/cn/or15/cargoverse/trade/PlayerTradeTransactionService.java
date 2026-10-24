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
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative validation and mutation for player trade transfers. */
public final class PlayerTradeTransactionService {
    private static final String REASON =
        "message.cargoverse.player_trade_point.reason.";

    private PlayerTradeTransactionService() {}

    public static Preview preview(ServerPlayer player,
                                  PlayerTradePointBlockEntity core,
                                  PlayerCargoTerminalBlockEntity terminal,
                                  String requestedGood, int requestedUnits) {
        if (player == null || core == null
            || !(player.level() instanceof ServerLevel level)) {
            return Preview.EMPTY;
        }
        if (terminal == null || terminal.core() != core || !core.isAvailable()) return Preview.EMPTY;
        CargoLocatorType locatorType = terminal.locatorType();
        CargoContainerInstance asset = nearbyContainer(level, terminal, player);
        if (asset == null) return new Preview(null, "", 0, 0, 0, 1.0D,
            0, false, "not_found");
        if(asset.hasCargo() && !asset.load().isInvalid()) ItemCargoLoads.option(asset.load());
        String goodId = locatorType == CargoLocatorType.UNLOADING
            && asset.hasCargo() ? asset.load().goodId()
            : ItemCargoKey.normalize(requestedGood);
        PlayerTradeListing listing = core.listing(goodId);
        int capacity = asset.hasCargo()
            ? asset.load().capacityIn(asset.container())
            : CargoLoadingRules.equipment(asset).capacityFor(goodId);
        int containerUnits = asset.hasCargo() ? asset.load().units() : 0;
        int units = Math.max(1, requestedUnits);
        String reason = validateCommon(core, asset, player);
        if (reason == null && listing == null) reason = "not_listed";
        if (reason == null && (requestedUnits<=0 || units*(long)(locatorType==CargoLocatorType.LOADING
            ? listing.salePrice() : listing.purchasePrice())>Integer.MAX_VALUE)) reason="invalid_amount";
        if (reason == null) {
            reason = validateTransfer(locatorType, listing, asset, goodId,
                containerUnits, capacity, units);
        }
        if (reason == null && locatorType == CargoLocatorType.UNLOADING
            && core.insertableWarehouseItems(ItemCargoLoads.identity(asset.load()), units) < units) reason = "stock_full";
        int price = quotedPrice(locatorType, listing, asset, units);
        if (reason == null) {
            if (locatorType == CargoLocatorType.LOADING) {
                if (CurrencyService.availableValue(player,
                    CurrencyService.DEFAULT_CURRENCY_ID) < price) {
                    reason = "insufficient_funds";
                } else if (!core.canCreditWallet(price)) reason = "point_wallet_full";
            } else {
                if (core.walletBalance() < price) reason = "point_funds_low";
                else if (!CurrencyService.canCredit(player,
                    CurrencyService.DEFAULT_CURRENCY_ID, price)) {
                    reason = "wallet_full";
                }
            }
        }
        return new Preview(asset, goodId, containerUnits, capacity,
            listing == null ? 0 : listing.units(),
            1.0D, price,
            reason == null, reason == null ? "" : reason);
    }

    /**
     * Builds the public instrument preview without assuming a particular
     * viewer. The actual transaction always calls {@link #preview} again and
     * therefore still enforces ownership, funds and point readiness.
     */
    public static Preview previewDisplay(ServerLevel level,
                                         PlayerTradePointBlockEntity core,
                                         PlayerCargoTerminalBlockEntity terminal,
                                         String requestedGood,
                                         int requestedUnits) {
        if (level == null || core == null || terminal == null) {
            return Preview.EMPTY;
        }
        if (terminal.core() != core || !core.isAvailable()) return Preview.EMPTY;
        CargoContainerInstance asset = detectedContainer(level, terminal);
        if (asset == null) return new Preview(null, "", 0, 0, 0, 1.0D,
            0, false, "not_found");

        CargoLocatorType locatorType = terminal.locatorType();
        if(asset.hasCargo() && !asset.load().isInvalid()) ItemCargoLoads.option(asset.load());
        String goodId = locatorType == CargoLocatorType.UNLOADING
            && asset.hasCargo() ? asset.load().goodId()
            : ItemCargoKey.normalize(requestedGood);
        PlayerTradeListing listing = core.listing(goodId);
        int capacity = asset.hasCargo()
            ? asset.load().capacityIn(asset.container())
            : CargoLoadingRules.equipment(asset).capacityFor(goodId);
        int containerUnits = asset.hasCargo() ? asset.load().units() : 0;
        int units = Math.max(1, requestedUnits);
        String reason = null;
        if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        if (reason == null && listing == null) reason = "not_listed";
        if (reason == null) {
            reason = validateTransfer(locatorType, listing, asset, goodId,
                containerUnits, capacity, units);
        }
        if (reason == null && locatorType == CargoLocatorType.UNLOADING
            && core.insertableWarehouseItems(ItemCargoLoads.identity(asset.load()), units) < units) reason = "stock_full";
        int price = quotedPrice(locatorType, listing, asset, units);
        return new Preview(asset, goodId, containerUnits, capacity,
            listing == null ? 0 : listing.units(),
            1.0D, price,
            reason == null, reason == null ? "" : reason);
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
                ? load(player, level, core, preview, units)
                : unload(player, level, core, preview, units);
        });
    }

    static Result load(ServerPlayer player, ServerLevel level,
                               PlayerTradePointBlockEntity core,
                               Preview preview, int units) {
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
            transfer = core.transferVaultItems(good.identity(), units, false);
            CargoInstanceRepository.get(level).save(updated);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            core.recordTrade(price, price, units);
            if (payment != null) payment.receipt().complete();
            transfer.complete();
            return success("loaded", units, price);
        } catch (RuntimeException exception) {
            core.debitWallet(core.walletBalance() - previousBalance);
            if (payment != null) payment.receipt().refund();
            if (transfer != null) transfer.rollback();
            core.refreshVaultStock();
            CargoInstanceRepository.get(level).save(asset);
            return failure("transaction_failed");
        }
    }

    static Result unload(ServerPlayer player, ServerLevel level,
                                 PlayerTradePointBlockEntity core,
                                 Preview preview, int units) {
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
            transfer = core.transferVaultItems(ItemCargoLoads.identity(loaded), units, true);
            CargoInstanceRepository.get(level).save(updated);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            core.recordTrade(price, -price, units);
            if (credit != null) credit.receipt().complete();
            transfer.complete();
            return success("unloaded", units, price);
        } catch (RuntimeException exception) {
            core.creditWallet(previousBalance - core.walletBalance());
            if (credit != null) credit.receipt().refund();
            if (transfer != null) transfer.rollback();
            core.refreshVaultStock();
            CargoInstanceRepository.get(level).save(asset);
            return failure("transaction_failed");
        }
    }

    /** The instrument and the actual transaction must quote the same amount. */
    private static int quotedPrice(CargoLocatorType type,
                                   PlayerTradeListing listing,
                                   CargoContainerInstance asset, int units) {
        long rawPrice = listing == null ? 0L : units * (long)(
            type == CargoLocatorType.LOADING
                ? listing.salePrice() : listing.purchasePrice());
        int price = (int)Math.min(Integer.MAX_VALUE, rawPrice);
        return price;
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

    private static String validateTransfer(CargoLocatorType locatorType,
                                           PlayerTradeListing listing,
                                           CargoContainerInstance asset,
                                           String goodId,
                                           int containerUnits,
                                           int capacity,
                                           int units) {
        return locatorType == CargoLocatorType.LOADING
            ? validateLoading(listing, asset, goodId, containerUnits,
                capacity, units)
            : validateUnloading(listing, asset, units);
    }

    private static String validateLoading(PlayerTradeListing listing,
                                          CargoContainerInstance asset,
                                          String goodId,
                                          int containerUnits,
                                          int capacity,
                                          int units) {
        if (!listing.salesEnabled()) return "sales_disabled";
        if (listing.sellableUnits() < units) return "stock_empty";
        String loadingReason = CargoLoadingRules.loadingReason(asset, goodId);
        if (loadingReason != null) return loadingReason;
        String loadedGood = asset.hasCargo()
            ? asset.load().cargoGood() : ItemCargoKey.NONE.id();
        if (!CargoLoadingRules.acceptsCurrentLoad(loadedGood, containerUnits,
            goodId)) return "other_cargo_loaded";
        return containerUnits + (long) units > capacity ? "overload" : null;
    }

    private static String validateUnloading(PlayerTradeListing listing,
                                            CargoContainerInstance asset,
                                            int units) {
        if (!asset.hasCargo()) return "empty";
        if (!listing.purchasesEnabled()) return "purchases_disabled";
        if (units > asset.load().units()) return "invalid_amount";
        return units > listing.purchasableUnits()
            ? "stock_full" : null;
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
        return CargoTerminalDetectionService.detect(level, terminal);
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
                          boolean allowed, String reason) {
        public static final Preview EMPTY = new Preview(null, "", 0, 0, 0,
            1.0D, 0, false, "not_found");
    }
    public record Result(boolean success, Component message) {}
}
