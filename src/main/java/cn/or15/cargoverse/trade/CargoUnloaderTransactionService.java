package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.physics.CargoMassPlaceholderHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Server-authoritative transaction owned by the physical cargo unloader. */
public final class CargoUnloaderTransactionService {
    private static final String REASON =
        "message.cargoverse.cargo_unloader.reason.";

    private CargoUnloaderTransactionService() {
    }

    public static Result tryUnload(ServerPlayer player, String tradePointId,
                                   long containerId, int requestedUnits) {
        if (player == null || containerId <= 0L
            || !(player.level() instanceof ServerLevel level)) {
            return failure("not_found");
        }
        String pointId = TradePointIds.effective(tradePointId);
        if (!TradePointRegistrationService.isActive(level, pointId)) {
            return failure("unbound");
        }
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance asset = repository.findById(containerId);
        if (asset == null) return failure("not_found");
        if (!asset.ownerId().equals(player.getUUID())) {
            return failure("not_owner");
        }
        if (!asset.isActive() || asset.isInvalid() || asset.load().isInvalid()) {
            return failure("invalid");
        }
        if (!asset.hasCargo()) return failure("empty");
        CargoLoad loaded = asset.load();
        if (CargoDataReloadListener.INSTANCE.get().good(
            ResourceLocation.tryParse(loaded.goodId())).isEmpty()) {
            return failure("unknown_good");
        }
        if (!asset.container().supports(loaded.goodId())) {
            return failure("incompatible_container");
        }
        TradePointDefinition definition =
            TradePointDefinitionResolver.resolve(level, pointId);
        TradePointState state =
            TradePointDayProcessor.recoveredState(level, pointId);
        if (!state.inputsCargoUnits().containsKey(loaded.cargoGood())) {
            return failure("not_demanded");
        }
        double marketRemaining = Math.max(0.0D,
            definition.inputCapacity(state.prosperityLevel())
                - TradePointInventoryService.inputUnits(state,
                    loaded.cargoGood()));
        int units = CargoTransactionQuantity.unloading(requestedUnits,
            loaded.units(), marketRemaining);
        if (units <= 0) return failure("inventory_full");
        double integrityRatio = loaded.maxIntegrity() <= 0.0D
            ? 1.0D : loaded.integrityRatio();
        int payout = safeRound(loaded.good().baseValuePerUnit()
            * (double) units * sellModifier(level, pointId,
                loaded.cargoGood()) * integrityRatio);
        if (payout > 0 && loaded.currencyId().isBlank()) {
            return failure("missing_currency");
        }
        if (payout > 0 && !CurrencyService.isValid(loaded.currencyId())) {
            return failure("invalid_currency");
        }
        if (payout > 0
            && !CurrencyService.give(player, loaded.currencyId(), payout)) {
            return failure("payment_failed");
        }

        int prosperityExperience = safeRound(
            loaded.good().prosperityExperiencePerUnit() * units
                * integrityRatio);
        int licenseExperience = safeRound(
            loaded.good().licenseExperiencePerUnit() * units
                * integrityRatio);
        double soldMass = loaded.good().unitMass() * units;
        int remainingUnits = loaded.units() - units;
        CargoLoad remaining = remainingUnits <= 0 ? CargoLoad.EMPTY
            : new CargoLoad(loaded.good(), remainingUnits, loaded.integrity(),
                loaded.affixState(), loaded.settlementCurrencyId(),
                proportionalRemainingCost(loaded.acquisitionCost(),
                    loaded.units(), remainingUnits), loaded.loadedGameTime(),
                loaded.status(), loaded.invalidReason(),
                loaded.statusSinceEpochMillis());
        repository.save(asset.withLoad(remaining));
        if (asset.physical() != null) {
            reassignMass(level, asset.physical(),
                asset.container().emptyMass() + remaining.cargoMass());
        }
        TradePointTransactionService.recordSale(level, pointId,
            loaded.cargoGood(), payout, prosperityExperience, units);
        CargoShippingLicenseSavedData.get(level).addExperience(
            player.getUUID(), licenseExperience);
        PlayerShippingStatsSavedData.get(level).recordSale(player.getUUID(),
            payout, integrityRatio, soldMass, level.getGameTime(),
            asset.createdGameTime(), ShippingStatsConfigReloadListener.INSTANCE
                .get().integrityScoreStep());
        return Result.success(Component.translatable(
            "message.cargoverse.cargo_unloader.unloaded", units,
            CurrencyService.displayName(loaded.currencyId()), payout));
    }

    private static Result failure(String reason) {
        return Result.failure(Component.translatable(REASON + reason));
    }

    private static double sellModifier(ServerLevel level, String tradePointId,
                                       String cargoGood) {
        return TradePointDayProcessor.recoveredState(level, tradePointId)
            .inputsCargoUnits().containsKey(cargoGood)
            ? TradePointPricingService.currentSellModifier(level,
                tradePointId, cargoGood) : 1.0D;
    }

    private static void reassignMass(ServerLevel level,
                                     CargoPhysicalState physical,
                                     double mass) {
        if (physical.origin() == null || physical.sizeX() <= 0
            || physical.sizeY() <= 0 || physical.sizeZ() <= 0) return;
        long volume = (long) physical.sizeX() * physical.sizeY()
            * physical.sizeZ();
        if (volume > 65_536L) return;
        List<BlockPos> positions = new ArrayList<>((int) volume);
        for (int x = 0; x < physical.sizeX(); x++) {
            for (int y = 0; y < physical.sizeY(); y++) {
                for (int z = 0; z < physical.sizeZ(); z++) {
                    positions.add(physical.origin().offset(x, y, z));
                }
            }
        }
        CargoMassPlaceholderHelper.assign(level, positions, mass);
    }

    private static int proportionalRemainingCost(int totalCost, int totalUnits,
                                                 int remainingUnits) {
        if (totalCost <= 0 || totalUnits <= 0 || remainingUnits <= 0) return 0;
        return safeRound(totalCost * (remainingUnits / (double) totalUnits));
    }

    private static int safeRound(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE
            : (int) Math.round(value);
    }

    public record Result(boolean success, Component message) {
        static Result success(Component message) {
            return new Result(true, message);
        }

        static Result failure(Component message) {
            return new Result(false, message);
        }
    }
}
