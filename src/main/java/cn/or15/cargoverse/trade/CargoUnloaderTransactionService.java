package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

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
        var detected=CargoInstanceRepository.get(level).findById(containerId);
        if(LivingCargoService.handles(detected)) return CargoTradeSerialExecutor.execute(level,()-> {
            var asset=CargoInstanceRepository.get(level).findById(containerId);
            var id=asset.load().content() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoLoad living?living.identity():null;
            var preview=NaturalLivingCargoService.preview(level,player,null,tradePointId,asset,id,true,requestedUnits,false);
            boolean success=preview.allowed()&&NaturalLivingCargoService.commit(level,player,null,tradePointId,preview,true,false);
            return success?Result.success(Component.literal("-"+preview.amount()+" mob")):failure(preview.reason()==null?"transaction_failed":preview.reason());
        });
        if(FluidCargoService.handles(detected)) return CargoTradeSerialExecutor.execute(level,()-> {
            var id=detected.load().content() instanceof cn.or15.cargoverse.cargo.fluid.FluidCargoLoad fluid?fluid.identity():null;
            var preview=FluidCargoService.preview(level,player,null,tradePointId,detected,id,true,requestedUnits,false);
            boolean success=preview.allowed() && FluidCargoService.commit(level,player,null,tradePointId,preview,true,false);
            return success?Result.success(Component.literal("-"+preview.amount()+" mB")):failure(preview.reason()==null?"transaction_failed":preview.reason());
        });
        return CargoTradeSerialExecutor.execute(level, () -> tryUnloadExclusive(
            player, level, tradePointId, containerId, requestedUnits));
    }

    private static Result tryUnloadExclusive(ServerPlayer player,
                                             ServerLevel level,
                                             String tradePointId,
                                             long containerId,
                                             int requestedUnits) {
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return failure("license_required");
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
        if (ItemCargoLoads.option(loaded) == null) {
            return failure("unknown_good");
        }
        if (loaded.capacityIn(asset.container()) <= 0) {
            return failure("incompatible_container");
        }
        TradePointDefinition definition =
            TradePointDefinitionResolver.resolve(level, pointId);
        TradePointState state =
            TradePointDayProcessor.recoveredState(level, pointId);
        var acquisition = state.resourceCatalog().acquisition(loaded.cargoGood()).orElse(null);
        if (acquisition == null) {
            return failure("not_demanded");
        }
        int units = loaded.content().measure().transferableAmount(requestedUnits, loaded.units(),TradePointAcquisitionLimit.remainingNative(state,loaded.cargoGood(),loaded.content().measure()));
        if (units <= 0) return failure("invalid_amount");
        if (!TradePointAcquisitionLimit.accepts(state, loaded.cargoGood(),
            units, loaded.content().measure())) {
            return failure("daily_limit_exceeded");
        }
        int payout;
        try { payout=loaded.content().measure().priceFor(units,acquisition.unitPrice(),
            sellModifier(level,pointId,loaded.cargoGood()),
            ManufacturerTradeService.signedSellModifier(level,pointId,player.getUUID())); }
        catch(ArithmeticException invalid) { return failure("invalid_amount"); }
        if (payout > 0 && loaded.currencyId().isBlank()) {
            return failure("missing_currency");
        }
        if (payout > 0 && !CurrencyService.isValid(loaded.currencyId())) {
            return failure("invalid_currency");
        }
        var experience = NaturalTransportExperienceService.quote(level, pointId, loaded, units, acquisition);
        CargoLoad remaining = CargoLoadMutation.remove(loaded, units);
        long completedAtEpochMillis = System.currentTimeMillis();
        CargoContainerInstance updated = asset.withLoad(remaining);
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            TradePointState previousPoint = TradePointDayProcessor.recoveredState(
                level, pointId);
            TradePointEconomySavedData pointData =
                TradePointEconomySavedData.get(level);
            CargoShippingLicenseSavedData licenses =
                CargoShippingLicenseSavedData.get(level);
            PlayerShippingStyleSavedData shippingStyle =
                PlayerShippingStyleSavedData.get(level);
            PlayerCareerStatisticsSavedData careerStatistics =
                PlayerCareerStatisticsSavedData.get(level);
            PlayerShippingStyleSavedData.CompletedLeg completedLeg =
                shippingStyle.completedLeg(player.getUUID(), pointId, asset);
            PlayerShippingProfileSavedData profiles =
                PlayerShippingProfileSavedData.get(level);
            ManufacturerTradeService.Contribution contribution =
                ManufacturerTradeService.supplyContribution(level, pointId,
                    loaded.cargoGood(), loaded.content().measure().operations(units));
            double previousReputation = contribution.awarded()
                ? profiles.manufacturerReputation(player.getUUID(),
                    contribution.manufacturer()) : 0.0D;
            Runnable shippingStyleRollback = shippingStyle.compensationFor(
                player.getUUID(), asset.containerId());
            Runnable careerStatisticsRollback =
                careerStatistics.compensationFor(player.getUUID());

            CurrencyService.CreditResult credit = CurrencyService.credit(player,
                loaded.currencyId(), payout);
            if (!credit.success()) return failure("payment_failed");
            transaction.addCompensation("unload.payment_given",
                credit.receipt()::refund);
            transaction.apply("unload.asset_saved",
                () -> repository.save(updated), () -> repository.save(asset));
            transaction.apply("unload.trade_recorded",
                () -> TradePointTransactionService.recordSale(level, pointId,
                    loaded.cargoGood(), payout, experience.prosperityExperience(), units),
                () -> pointData.put(previousPoint));
            transaction.apply("unload.license_recorded",
                () -> licenses.addExperience(player.getUUID(),
                    experience.licenseExperience()),
                licenses.compensationFor(player.getUUID()));
            transaction.apply("unload.shipping_style_recorded",
                () -> shippingStyle.recordPortMutation(level,
                    player.getUUID(), pointId, asset, updated),
                shippingStyleRollback);
            transaction.apply("unload.career_statistics_recorded", () -> {
                CargoTradeCareerStatistics.recordDelivery(careerStatistics,
                    player.getUUID(), completedLeg, pointId, loaded,
                    remaining, units, payout, completedAtEpochMillis);
            }, careerStatisticsRollback);
            ManufacturerTradeService.recordDiscovery(transaction, level,
                pointId, player.getUUID(),
                "unload.manufacturer_discovered");
            if (contribution.awarded()) {
                transaction.apply("unload.manufacturer_reputation_recorded",
                    () -> profiles.addManufacturerReputation(player.getUUID(),
                        contribution.manufacturer(), contribution.points()),
                    () -> profiles.setManufacturerReputation(player.getUUID(),
                        contribution.manufacturer(), previousReputation));
            }
            credit.receipt().complete();
            transaction.commit();
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error("Failed to unload cargo {} from ship {}",
                loaded.cargoGood(), asset.containerId(), exception);
            return failure("transaction_failed");
        }
        CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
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
            .resourceCatalog().acquisition(cargoGood).isPresent()
            ? TradePointPricingService.currentSellModifier(level,
                tradePointId, cargoGood) : 1.0D;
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
