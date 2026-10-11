package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.CargoSpatialIndex;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Minimal server-authoritative economy used by player-operated points. */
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
        if (reason == null && locatorType == CargoLocatorType.LOADING) {
            if (!listing.salesEnabled()) reason = "sales_disabled";
            else if (listing.units() < units) reason = "stock_empty";
            else if (!asset.container().supports(goodId)) reason = "incompatible_container";
            else if (!CargoLoadingRules.acceptsCurrentLoad(
                asset.hasCargo() ? asset.load().cargoGood() : CargoGood.NONE.id(),
                containerUnits, goodId)) reason = "other_cargo_loaded";
            else if (containerUnits + (long) units > capacity) reason = "overload";
        } else if (reason == null) {
            if (!asset.hasCargo()) reason = "empty";
            else if (!listing.purchasesEnabled()) reason = "purchases_disabled";
            else if (units > asset.load().units()) reason = "invalid_amount";
            else if (listing.units() + (long) units > listing.capacity()) {
                reason = "stock_full";
            }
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
                                         int requestedUnits,
                                         long selectedContainerId) {
        if (level == null || core == null || terminal == null) {
            return Preview.EMPTY;
        }
        List<CargoContainerInstance> containers = nearbyContainers(level,
            terminal);
        CargoContainerInstance asset = containers.stream()
            .filter(value -> value.containerId() == selectedContainerId)
            .findFirst().orElse(containers.isEmpty() ? null
                : containers.getFirst());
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
        if (reason == null && locatorType == CargoLocatorType.LOADING) {
            if (!listing.salesEnabled()) reason = "sales_disabled";
            else if (listing.units() < units) reason = "stock_empty";
            else if (!asset.container().supports(goodId)) {
                reason = "incompatible_container";
            } else if (!CargoLoadingRules.acceptsCurrentLoad(
                asset.hasCargo() ? asset.load().cargoGood() : CargoGood.NONE.id(),
                containerUnits, goodId)) reason = "other_cargo_loaded";
            else if (containerUnits + (long) units > capacity) {
                reason = "overload";
            }
        } else if (reason == null) {
            if (!asset.hasCargo()) reason = "empty";
            else if (!listing.purchasesEnabled()) reason = "purchases_disabled";
            else if (units > asset.load().units()) reason = "invalid_amount";
            else if (listing.units() + (long) units > listing.capacity()) {
                reason = "stock_full";
            }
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
                ? load(player, level, core, preview, units)
                : unload(player, level, core, preview, units);
        });
    }

    private static Result load(ServerPlayer player, ServerLevel level,
                               PlayerTradePointBlockEntity core,
                               Preview preview, int units) {
        CargoContainerInstance asset = preview.container();
        ResourceLocation goodId = ResourceLocation.tryParse(preview.goodId());
        var data = CargoDataReloadListener.INSTANCE.get();
        CargoGoodDefinition good = data.good(goodId).orElse(null);
        ResourceLocation containerId = ResourceLocation.tryParse(
            asset.containerDefinitionId());
        CargoContainerDefinition container = data.container(containerId).orElse(null);
        if (good == null || container == null) return failure("unknown_good");
        int price = preview.price();
        CurrencyService.PaymentResult payment = core.isOwner(player) ? null
            : CurrencyService.take(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (payment != null && !payment.success()) return failure("insufficient_funds");
        long previousBalance = core.walletBalance();
        PlayerTradeListing previousListing = core.listing(preview.goodId());
        try {
            if (!core.isOwner(player) && !core.creditWallet(price)) {
                if (payment != null) payment.receipt().refund();
                return failure("point_wallet_full");
            }
            CargoContainerInstance updated = CargoLoadAssembler.appendWithIntegrity(
                asset, container, good, units, previousListing.averageIntegrity(),
                CurrencyService.DEFAULT_CURRENCY_ID, price, level.getGameTime());
            core.putListing(previousListing.withdraw(units));
            CargoInstanceRepository.get(level).save(updated);
            if (payment != null) payment.receipt().complete();
            core.recordTrade(price, price);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            return success("loaded", units, price);
        } catch (RuntimeException exception) {
            if (!core.isOwner(player)) {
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
                                 Preview preview, int units) {
        CargoContainerInstance asset = preview.container();
        CargoLoad loaded = asset.load();
        int price = preview.price();
        long previousBalance = core.walletBalance();
        PlayerTradeListing previousListing = core.listing(preview.goodId());
        CurrencyService.CreditResult credit = core.isOwner(player) ? null
            : CurrencyService.credit(player, CurrencyService.DEFAULT_CURRENCY_ID,
                price);
        if (credit != null && !credit.success()) return failure("wallet_full");
        try {
            if (!core.isOwner(player) && !core.debitWallet(price)) {
                if (credit != null) credit.receipt().refund();
                return failure("point_funds_low");
            }
            CargoContainerInstance updated = asset.withLoad(
                CargoLoadMutation.remove(loaded, units));
            core.putListing(previousListing.deposit(units,
                loaded.integrityRatio()));
            CargoInstanceRepository.get(level).save(updated);
            if (credit != null) credit.receipt().complete();
            core.recordTrade(price, -price);
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            return success("unloaded", units, price);
        } catch (RuntimeException exception) {
            if (!core.isOwner(player)) {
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

    private static CargoContainerInstance nearbyContainer(ServerLevel level,
        PlayerCargoTerminalBlockEntity terminal,
        ServerPlayer player) {
        List<CargoContainerInstance> containers = nearbyContainers(level,
            terminal).stream().filter(value -> value.ownerId().equals(
                player.getUUID())).toList();
        return containers.stream().filter(value -> value.containerId()
            == terminal.selectedContainerId()).findFirst()
            .orElse(containers.isEmpty() ? null : containers.getFirst());
    }

    /** Sorted physical cargo within the terminal-owned detection volume. */
    public static List<CargoContainerInstance> nearbyContainers(
        ServerLevel level, PlayerCargoTerminalBlockEntity terminal) {
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        var box = terminal.areaBounds();
        return repository.queryPhysicalBounds(box.minX, box.minY, box.minZ,
                box.maxX, box.maxY, box.maxZ).stream()
            .sorted(Comparator.comparingDouble(cargo ->
                squaredDistance(cargo, terminal.getBlockPos())))
            .map(cargo -> repository.findById(cargo.containerId()))
            .filter(java.util.Objects::nonNull)
            .toList();
    }

    private static double squaredDistance(CargoSpatialIndex.IndexedCargo cargo,
                                          net.minecraft.core.BlockPos pos) {
        double dx = cargo.x() - (pos.getX() + 0.5D);
        double dy = cargo.y() - (pos.getY() + 0.5D);
        double dz = cargo.z() - (pos.getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz;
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
