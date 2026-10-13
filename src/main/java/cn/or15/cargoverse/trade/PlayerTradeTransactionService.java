package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Minimal server-authoritative economy used by player-operated points. */
/** Server-authoritative validation and mutation for player trade transfers. */
public final class PlayerTradeTransactionService {
    private static final String REASON =
        "message.cargoverse.player_trade_point.reason.";

    private PlayerTradeTransactionService() {}

    /**
     * Visible goods for player-operated loading/unloading terminals. Loading
     * shows stocked goods and optionally applies the public sale reserve;
     * unloading exposes only the cargo currently inside the selected box.
     */
    public static List<CargoGoodDefinition> availableTransferGoods(
        PlayerTradePointBlockEntity core, CargoContainerInstance container,
        boolean unloading, boolean ownerAccess) {
        if (core == null) return List.of();
        var data = CargoDataReloadListener.INSTANCE.get();
        if (unloading) {
            if (container == null || !container.hasCargo()) return List.of();
            ResourceLocation id = ResourceLocation.tryParse(
                container.load().goodId());
            return id == null ? List.of() : data.good(id).stream().toList();
        }
        return core.listingSnapshot().stream()
            .filter(listing -> ownerAccess
                ? listing.units() > 0 : listing.sellableUnits() > 0)
            .filter(listing -> CargoLoadingRules.acceptsContainer(container,
                listing.cargoGoodId()))
            .sorted(Comparator.comparing(PlayerTradeListing::cargoGoodId))
            .map(listing -> ResourceLocation.tryParse(listing.cargoGoodId()))
            .filter(java.util.Objects::nonNull)
            .map(data::good)
            .flatMap(java.util.Optional::stream)
            .toList();
    }

    public static Preview preview(ServerPlayer player,
                                  PlayerTradePointBlockEntity core,
                                  PlayerCargoTerminalBlockEntity terminal,
                                  String requestedGood, int requestedUnits) {
        if (player == null || core == null
            || !(player.level() instanceof ServerLevel level)) {
            return Preview.EMPTY;
        }
        CargoLocatorType locatorType = terminal.locatorType();
        CargoContainerInstance asset = nearbyContainer(level, terminal, player);
        if (asset == null) return new Preview(null, "", 0, 0, 0, 1.0D,
            0, false, "not_found");
        String goodId = locatorType == CargoLocatorType.UNLOADING
            && asset.hasCargo() ? asset.load().goodId()
            : CargoGood.normalize(requestedGood);
        PlayerTradeListing listing = core.listing(goodId);
        int capacity = asset.hasCargo()
            ? asset.container().capacityFor(asset.load().goodId())
            : asset.container().capacityFor(goodId);
        int containerUnits = asset.hasCargo() ? asset.load().units() : 0;
        int units = Math.max(1, requestedUnits);
        boolean owner = core.isOwner(player);
        String reason = validateCommon(core, asset, player);
        if (reason == null && listing == null) reason = "not_listed";
        if (reason == null) {
            reason = validateTransfer(locatorType, listing, asset, goodId,
                containerUnits, capacity, units, owner);
        }
        long rawPrice = listing == null ? 0L : units * (long)(
            locatorType == CargoLocatorType.LOADING
                ? listing.salePrice() : listing.purchasePrice());
        int price = (int)Math.min(Integer.MAX_VALUE, rawPrice);
        if (locatorType == CargoLocatorType.UNLOADING && asset.hasCargo()) {
            price = (int) Math.min(Integer.MAX_VALUE, Math.round(price
                * Math.max(0.0D, asset.load().integrityRatio())));
        }
        if (owner) price = 0;
        if (reason == null && !owner) {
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
            listing == null ? 1.0D : listing.averageIntegrity(), price,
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
        CargoContainerInstance asset = detectedContainer(level, terminal);
        if (asset == null) return new Preview(null, "", 0, 0, 0, 1.0D,
            0, false, "not_found");

        CargoLocatorType locatorType = terminal.locatorType();
        String goodId = locatorType == CargoLocatorType.UNLOADING
            && asset.hasCargo() ? asset.load().goodId()
            : CargoGood.normalize(requestedGood);
        PlayerTradeListing listing = core.listing(goodId);
        int capacity = asset.hasCargo()
            ? asset.container().capacityFor(asset.load().goodId())
            : asset.container().capacityFor(goodId);
        int containerUnits = asset.hasCargo() ? asset.load().units() : 0;
        int units = Math.max(1, requestedUnits);
        String reason = null;
        if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        if (reason == null && listing == null) reason = "not_listed";
        if (reason == null) {
            reason = validateTransfer(locatorType, listing, asset, goodId,
                containerUnits, capacity, units, false);
        }
        long rawPrice = listing == null ? 0L : units * (long)(
            locatorType == CargoLocatorType.LOADING
                ? listing.salePrice() : listing.purchasePrice());
        int price = (int)Math.min(Integer.MAX_VALUE, rawPrice);
        if (locatorType == CargoLocatorType.UNLOADING && asset.hasCargo()) {
            price = (int)Math.min(Integer.MAX_VALUE, Math.round(price
                * Math.max(0.0D, asset.load().integrityRatio())));
        }
        return new Preview(asset, goodId, containerUnits, capacity,
            listing == null ? 0 : listing.units(),
            listing == null ? 1.0D : listing.averageIntegrity(), price,
            reason == null, reason == null ? "" : reason);
    }

    public static Result transact(ServerPlayer player,
                                  PlayerTradePointBlockEntity core,
                                  PlayerCargoTerminalBlockEntity terminal,
                                  String goodId, int units) {
        if (!(player.level() instanceof ServerLevel level)) return failure("not_found");
        return CargoTradeSerialExecutor.execute(level, () -> {
            CargoLocatorType locatorType = terminal.locatorType();
            Preview preview = preview(player, core, terminal, goodId, units);
            if (!preview.allowed()) return failure(preview.reason());
            return locatorType == CargoLocatorType.LOADING
                ? load(player, level, core, preview, units, false)
                : unload(player, level, core, preview, units, false);
        });
    }

    /**
     * Previews a free management transfer through the trade point's
     * bound loading or unloading area. Public offer switches, target/reserve
     * amounts and the settlement unit deliberately do not participate.
     */
    public static Preview previewOwnerWarehouse(ServerLevel level,
        PlayerTradePointBlockEntity core, PlayerCargoTerminalBlockEntity terminal,
        boolean unloading, String requestedGood, int requestedUnits) {
        if (level == null || core == null || terminal == null
            || terminal.terminalType() != (unloading
                ? PlayerCargoTerminalType.UNLOADER
                : PlayerCargoTerminalType.LOADER)
            || !core.isBoundComponent(terminal.componentType(),
                terminal.getBlockPos())) return Preview.EMPTY;

        String goodId = CargoGood.normalize(requestedGood);
        int units = Math.max(1, requestedUnits);
        CargoContainerInstance asset = detectedContainer(level, terminal);
        if (asset != null && (!asset.ownerId().equals(core.ownerId())
            || unloading && (!asset.hasCargo()
                || !goodId.equals(asset.load().goodId()))
            || !unloading && (!asset.container().supports(goodId)
                || !CargoLoadingRules.acceptsCurrentLoad(
                    asset.hasCargo() ? asset.load().cargoGood()
                        : CargoGood.NONE.id(),
                    asset.hasCargo() ? asset.load().units() : 0, goodId)))) {
            asset = null;
        }
        if (asset == null) return new Preview(null, goodId, 0, 0, 0,
            1.0D, 0, false, "not_found");

        PlayerTradeListing listing = core.listing(goodId);
        int stock = listing == null ? 0 : listing.units();
        double stockIntegrity = listing == null ? 1.0D
            : listing.averageIntegrity();
        int containerUnits = asset.hasCargo() ? asset.load().units() : 0;
        int containerCapacity = asset.hasCargo()
            ? asset.container().capacityFor(asset.load().goodId())
            : asset.container().capacityFor(goodId);
        String reason = null;
        if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        if (reason == null && unloading) {
            if (!asset.hasCargo()) reason = "empty";
            else if (units > asset.load().units()) reason = "invalid_amount";
            else if (stock + (long)units > PlayerTradeListing.MAX_CAPACITY) {
                reason = "stock_full";
            }
        } else if (reason == null) {
            if (listing == null || stock < units) reason = "stock_empty";
            else if (containerUnits + (long)units > containerCapacity) {
                reason = "overload";
            }
        }
        return new Preview(asset, goodId, containerUnits, containerCapacity,
            stock, stockIntegrity, 0, reason == null,
            reason == null ? "" : reason);
    }

    /** Executes a management-authorized, zero-currency warehouse transfer. */
    public static Result transactOwnerWarehouse(ServerPlayer player,
        PlayerTradePointBlockEntity core, PlayerCargoTerminalBlockEntity terminal,
        boolean unloading, String goodId, int units) {
        if (player == null || core == null || !core.canManage(player)
            || !(player.level() instanceof ServerLevel level)) {
            return new Result(false, Component.translatable(
                "message.cargoverse.player_trade_point.manager_only"));
        }
        return CargoTradeSerialExecutor.execute(level, () -> {
            Preview preview = previewOwnerWarehouse(level, core, terminal,
                unloading, goodId, units);
            if (!preview.allowed()) return failure(preview.reason());
            Result mutation = unloading
                ? unload(player, level, core, preview, units, true)
                : load(player, level, core, preview, units, true);
            if (!mutation.success()) return mutation;
            return new Result(true, Component.translatable(unloading
                ? "message.cargoverse.player_trade_point.owner_unloaded"
                : "message.cargoverse.player_trade_point.owner_loaded", units));
        });
    }

    private static Result load(ServerPlayer player, ServerLevel level,
                               PlayerTradePointBlockEntity core,
                               Preview preview, int units,
                               boolean managementTransfer) {
        CargoContainerInstance asset = preview.container();
        ResourceLocation goodId = ResourceLocation.tryParse(preview.goodId());
        var data = CargoDataReloadListener.INSTANCE.get();
        CargoGoodDefinition good = data.good(goodId).orElse(null);
        ResourceLocation containerId = ResourceLocation.tryParse(
            asset.containerDefinitionId());
        CargoContainerDefinition container = data.container(containerId).orElse(null);
        if (good == null || container == null) return failure("unknown_good");
        int price = preview.price();
        boolean freeTransfer = managementTransfer || core.isOwner(player);
        CurrencyService.PaymentResult payment = freeTransfer ? null
            : CurrencyService.take(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (payment != null && !payment.success()) return failure("insufficient_funds");
        long previousBalance = core.walletBalance();
        PlayerTradeListing previousListing = core.listing(preview.goodId());
        try {
            if (!freeTransfer && !core.creditWallet(price)) {
                if (payment != null) payment.receipt().refund();
                return failure("point_wallet_full");
            }
            CargoContainerInstance updated = CargoLoadAssembler.appendWithIntegrity(
                asset, container, good, units, previousListing.averageIntegrity(),
                CurrencyService.DEFAULT_CURRENCY_ID, price, level.getGameTime());
            core.putListing(previousListing.withdraw(units));
            CargoInstanceRepository.get(level).save(updated);
            if (payment != null) payment.receipt().complete();
            core.recordTrade(price, price, units);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            return success("loaded", units, price);
        } catch (RuntimeException exception) {
            if (!freeTransfer) {
                core.debitWallet(core.walletBalance() - previousBalance);
                if (payment != null) payment.receipt().refund();
            }
            core.putListing(previousListing);
            CargoInstanceRepository.get(level).save(asset);
            return failure("transaction_failed");
        }
    }

    private static Result unload(ServerPlayer player, ServerLevel level,
                                 PlayerTradePointBlockEntity core,
                                 Preview preview, int units,
                                 boolean managementTransfer) {
        CargoContainerInstance asset = preview.container();
        CargoLoad loaded = asset.load();
        int price = preview.price();
        long previousBalance = core.walletBalance();
        PlayerTradeListing previousListing = core.listing(preview.goodId());
        if (previousListing == null) {
            ResourceLocation goodId = ResourceLocation.tryParse(
                preview.goodId());
            CargoGoodDefinition good = CargoDataReloadListener.INSTANCE.get()
                .good(goodId).orElse(null);
            if (good == null) return failure("unknown_good");
            previousListing = PlayerTradeListing.defaults(preview.goodId(),
                good.baseValue());
        }
        boolean freeTransfer = managementTransfer || core.isOwner(player);
        CurrencyService.CreditResult credit = freeTransfer ? null
            : CurrencyService.credit(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (credit != null && !credit.success()) return failure("wallet_full");
        try {
            if (!freeTransfer && !core.debitWallet(price)) {
                if (credit != null) credit.receipt().refund();
                return failure("point_funds_low");
            }
            CargoContainerInstance updated = asset.withLoad(
                CargoLoadMutation.remove(loaded, units));
            core.putListing(previousListing.deposit(units,
                loaded.integrityRatio()));
            CargoInstanceRepository.get(level).save(updated);
            if (credit != null) credit.receipt().complete();
            core.recordTrade(price, -price, units);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            return success("unloaded", units, price);
        } catch (RuntimeException exception) {
            if (!freeTransfer) {
                core.creditWallet(previousBalance - core.walletBalance());
                if (credit != null) credit.receipt().refund();
            }
            core.putListing(previousListing);
            CargoInstanceRepository.get(level).save(asset);
            return failure("transaction_failed");
        }
    }

    private static String validateCommon(PlayerTradePointBlockEntity core,
                                         CargoContainerInstance asset,
                                         ServerPlayer player) {
        if (!core.isOperational() && !core.isOwner(player)) return "closed";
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
                                           int units,
                                           boolean owner) {
        return locatorType == CargoLocatorType.LOADING
            ? validateLoading(listing, asset, goodId, containerUnits,
                capacity, units, owner)
            : validateUnloading(listing, asset, units);
    }

    private static String validateLoading(PlayerTradeListing listing,
                                          CargoContainerInstance asset,
                                          String goodId,
                                          int containerUnits,
                                          int capacity,
                                          int units,
                                          boolean owner) {
        if (!listing.salesEnabled()) return "sales_disabled";
        int available = owner ? listing.units() : listing.sellableUnits();
        if (available < units) return "stock_empty";
        if (!asset.container().supports(goodId)) {
            return "incompatible_container";
        }
        String loadedGood = asset.hasCargo()
            ? asset.load().cargoGood() : CargoGood.NONE.id();
        if (!CargoLoadingRules.acceptsCurrentLoad(loadedGood, containerUnits,
            goodId)) return "other_cargo_loaded";
        return containerUnits + (long) units > capacity ? "overload" : null;
    }

    private static String validateUnloading(PlayerTradeListing listing,
                                            CargoContainerInstance asset,
                                            int units) {
        if (!asset.hasCargo()) return "empty";
        if (!listing.purchasesEnabled()) return "purchases_disabled";
        if (asset.load().integrityRatio() * 100.0D + 1.0E-9D
            < listing.minimumPurchaseIntegrity()) {
            return "purchase_integrity_low";
        }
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
                          int stock, double stockIntegrity, int price,
                          boolean allowed, String reason) {
        public static final Preview EMPTY = new Preview(null, "", 0, 0, 0,
            1.0D, 0, false, "not_found");
    }
    public record Result(boolean success, Component message) {}
}
