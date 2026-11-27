package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.TradeKind;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/** Server-authoritative good options and loading transaction. */
public final class CargoLoadingService {
    private static final String REASON = "message.cargoverse.container_loader.reason.";

    private CargoLoadingService() {}

    /**
     * Server-authoritative loading entry for packaged world controls. The caller
     * owns spatial selection; this method retains ownership, cargo, economy and
     * compatibility validation plus the same transactional mutation as the GUI.
     */
    public static Result tryLoadAtTradePoint(ServerPlayer player,
                                             String tradePointId,
                                             long containerId,
                                             String requestedCargoGood,
                                             int requestedUnits) {
        if (player == null || containerId <= 0L
            || requestedUnits <= 0
            || !(player.level() instanceof ServerLevel level)) {
            return Result.failure(Component.translatable(REASON + "not_found"));
        }
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(requestedCargoGood)==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) {
            return CargoTradeSerialExecutor.execute(level,()-> {
                var asset=cn.or15.cargoverse.cargo.CargoInstanceRepository.get(level).findById(containerId);
                var id=new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(cn.or15.cargoverse.cargo.content.CargoSelectors.entityId(requestedCargoGood));
                var preview=NaturalLivingCargoService.preview(level,player,null,tradePointId,asset,id,false,requestedUnits,false);
                boolean success=preview.allowed()&&NaturalLivingCargoService.commit(level,player,null,tradePointId,preview,false,false);
                return success?Result.success(Component.literal("+"+preview.amount()+" mob"),preview.amount()):Result.failure(Component.translatable(REASON+(preview.reason()==null?"transaction_failed":preview.reason())));
            });
        }
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(requestedCargoGood).isFluid()) {
            return CargoTradeSerialExecutor.execute(level,()-> {
                var asset=cn.or15.cargoverse.cargo.CargoInstanceRepository.get(level).findById(containerId);
                var id=cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().fluid(net.minecraft.resources.ResourceLocation.tryParse(requestedCargoGood)).orElse(null);
                var preview=FluidCargoService.preview(level,player,null,tradePointId,asset,id,false,requestedUnits);
                boolean success=preview.allowed() && FluidCargoService.commit(level,player,null,tradePointId,preview,false);
                return success?Result.success(Component.literal("+"+preview.amount()+" mB"),preview.amount()):Result.failure(Component.translatable(REASON+(preview.reason()==null?"transaction_failed":preview.reason())));
            });
        }
        return CargoTradeSerialExecutor.execute(level, () -> tryLoadExclusive(
            player, level, tradePointId, containerId, requestedCargoGood,
            requestedUnits));
    }

    /**
     * Administrator-only cargo mutation used by the command layer. This keeps
     * container compatibility, capacity, affix resolution and physical refresh
     * identical to a normal load without consuming trade-point stock, charging
     * currency, or recording a player trade.
     */
    public static Result addCargoAsAdmin(ServerLevel level, long containerId,
                                         String requestedCargoGood,
                                         int requestedUnits) {
        if (level == null || containerId <= 0L || requestedUnits <= 0) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.invalid_arguments"));
        }
        return CargoTradeSerialExecutor.execute(level, () ->
            addCargoAsAdminExclusive(level, containerId, requestedCargoGood,
                requestedUnits));
    }

    private static Result addCargoAsAdminExclusive(ServerLevel level,
                                                    long containerId,
                                                    String requestedCargoGood,
                                                    int requestedUnits) {
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance asset = repository.findById(containerId);
        if (asset == null) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.not_found", containerId));
        }
        if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.invalid_container", containerId));
        }

        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation containerDefinitionId = ResourceLocation.tryParse(
            asset.containerDefinitionId());
        CargoContainerDefinition container = containerDefinitionId == null
            ? null : data.container(containerDefinitionId).orElse(null);
        if (container == null) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.unknown_container",
                asset.containerDefinitionId()));
        }

        String cargoGood = ItemCargoKey.normalize(requestedCargoGood);
        ResourceLocation goodId = ResourceLocation.tryParse(cargoGood);
        ItemCargoOption good = goodId == null ? null
            : data.good(goodId).orElse(null);
        if (good == null) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.unknown_good",
                requestedCargoGood));
        }
        if (!CargoLoadingRules.acceptsContainer(asset, good.id().toString())) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.incompatible",
                cargoGood, containerId));
        }

        CargoLoad previousLoad = asset.load();
        String currentGood = asset.hasCargo() ? previousLoad.cargoGood()
            : ItemCargoKey.NONE.id();
        int currentUnits = asset.hasCargo() ? previousLoad.units() : 0;
        if (!CargoLoadingRules.acceptsCurrentLoad(currentGood, currentUnits,
            cargoGood)) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.other_cargo_loaded",
                currentGood));
        }

        int capacity = CargoLoadingRules.equipment(asset).capacityFor(cargoGood);
        int remaining = CargoLoadingRules.remainingCapacity(capacity,
            currentUnits);
        if (remaining <= 0) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.full", containerId));
        }
        int addedAmount=good.measure().transferableAmount(requestedUnits,Integer.MAX_VALUE,remaining);
        CargoContainerInstance updated;
        try {

            String currencyId = asset.hasCargo()
                && !previousLoad.settlementCurrencyId().isBlank()
                ? previousLoad.settlementCurrencyId()
                : good.tradeCurrency().toString();
            updated = CargoLoadAssembler.append(level, asset, container, good,
                addedAmount, currencyId, 0, level.getGameTime());
            repository.save(updated);
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error(
                "Failed to add administrator cargo {} into container {}",
                cargoGood, containerId, exception);
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.failed"));
        }
        CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
        return Result.success(Component.translatable(
            "command.cargoverse.container.add.success", addedAmount,
            good.displayName(), containerId), addedAmount);
    }

    private static Result tryLoadExclusive(ServerPlayer player,
                                           ServerLevel level,
                                           String tradePointId,
                                           long containerId,
                                           String requestedCargoGood,
                                           int requestedUnits) {
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return Result.failure(Component.translatable(
                REASON + "license_required"));
        }
        String cargoGood = ItemCargoKey.normalize(requestedCargoGood);
        CargoContainerInstance asset = CargoInstanceRepository.get(level)
            .findById(containerId);
        LoadingContext loadingContext = context(level, tradePointId);
        ContainerEvaluation containerEval = evaluateContainer(level, player,
            loadingContext, asset);
        OptionEvaluation option = evaluateOption(level, loadingContext,
            containerEval, cargoGood);
        if (!option.selectable()) {
            return Result.failure(Component.translatable(option.reason()));
        }
        return executeLoad(player, level, loadingContext.tradePointId(),
            containerEval.instance(), containerEval.container(), option.good(),
            option.currencyId(), requestedUnits);
    }

    private static Result executeLoad(ServerPlayer player, ServerLevel level,
                                      String tradePointId,
                                      CargoContainerInstance asset,
                                      CargoContainerDefinition container,
                                      ItemCargoOption good,
                                      String currencyId,
                                      int requestedUnits) {
        String cargoGood = good.id().toString();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);

        CargoLoad previousLoad = asset.load();
        int currentUnits = asset.hasCargo() ? previousLoad.units() : 0;
        int capacity = CargoLoadingRules.equipment(asset).capacityFor(good.id().toString());
        CargoTransactionQuantity.Loading quantity = CargoTransactionQuantity.loading(
            requestedUnits, good.measure().availableNative(TradePointInventoryService.outputUnits(level,
                tradePointId, cargoGood)),
            CargoLoadingRules.remainingCapacity(capacity, currentUnits), good.measure());
        if (quantity.effectiveUnits() <= 0) return Result.failure(Component.translatable(REASON + "stock_empty"));
        int addedUnits = quantity.effectiveUnits();
        int transactionPrice;
        try { transactionPrice = good.measure().priceFor(addedUnits,
            TradePointPricingService.baseUnitPrice(level, tradePointId, cargoGood, false),
            TradePointPricingService.currentBuyModifier(level, tradePointId,cargoGood),
            ManufacturerTradeService.signedBuyModifier(level, tradePointId,player.getUUID())); }
        catch(ArithmeticException invalid) { return Result.failure(Component.translatable(REASON+"invalid_amount")); }
        CargoContainerInstance updated;
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment = CurrencyService.take(player,
                currencyId, transactionPrice);
            if (!payment.success()) {
                return Result.failure(Component.translatable(REASON + "insufficient_funds"));
            }
            transaction.addCompensation("load.payment_taken",
                payment.receipt()::refund);

            TradePointState previousPoint = TradePointDayProcessor.recoveredState(
                level, tradePointId);
            TradePointEconomySavedData pointData =
                TradePointEconomySavedData.get(level);
            if (!TradePointInventoryService.consumeOutputAmount(level,
                tradePointId, cargoGood, addedUnits, good.measure())) {
                return Result.failure(Component.translatable(REASON + "stock_changed"));
            }
            transaction.addCompensation("load.output_stock_consumed",
                () -> pointData.put(previousPoint));

            CargoDataSet data = CargoDataReloadListener.INSTANCE.get();

            updated = CargoLoadAssembler.append(level, asset, container, good,
                addedUnits, currencyId, transactionPrice,
                level.getGameTime());
            PlayerShippingStyleSavedData shippingStyle =
                PlayerShippingStyleSavedData.get(level);
            PlayerCareerStatisticsSavedData careerStatistics =
                PlayerCareerStatisticsSavedData.get(level);
            PlayerShippingStyleSavedData.CompletedLeg completedLeg =
                shippingStyle.completedLeg(player.getUUID(), tradePointId,
                    asset);
            Runnable shippingStyleRollback = shippingStyle.compensationFor(
                player.getUUID(), asset.containerId());
            Runnable careerStatisticsRollback =
                careerStatistics.compensationFor(player.getUUID());
            transaction.apply("load.asset_saved",
                () -> repository.save(updated), () -> repository.save(asset));
            transaction.apply("load.trade_recorded",
                () -> TradePointTransactionService.recordPurchase(level,
                    tradePointId, cargoGood, transactionPrice, addedUnits),
                () -> pointData.put(previousPoint));
            transaction.apply("load.shipping_style_recorded",
                () -> shippingStyle.recordPortMutation(level,
                    player.getUUID(), tradePointId, asset, updated),
                shippingStyleRollback);
            transaction.apply("load.career_statistics_recorded", () -> {
                CargoTradeCareerStatistics.record(level, careerStatistics, player.getUUID(),
                    completedLeg, tradePointId, transactionPrice, TradeKind.CARGO_PURCHASE,
                    System.currentTimeMillis());
            }, careerStatisticsRollback);
            ManufacturerTradeService.recordDiscovery(transaction, level,
                tradePointId, player.getUUID(),
                "load.manufacturer_discovered");
            payment.receipt().complete();
            transaction.commit();
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error("Failed to load cargo {} into ship {}",
                cargoGood, asset.containerId(), exception);
            return Result.failure(Component.translatable(REASON + "transaction_failed"));
        }
        CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
        return Result.success(Component.translatable(
            "message.cargoverse.container_loader.loaded", addedUnits,
            cargoName(cargoGood), CurrencyService.displayName(currencyId),
            transactionPrice), addedUnits);
    }

    private static ContainerEvaluation evaluateContainer(ServerLevel level,
                                                          ServerPlayer player,
                                                          LoadingContext context,
                                                          CargoContainerInstance instance) {
        if (instance == null) return new ContainerEvaluation(null, null, false,
            REASON + "missing_runtime");
        CargoContainerInstance asset = instance;
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation definitionId = ResourceLocation.tryParse(asset.containerDefinitionId());
        CargoContainerDefinition container = definitionId == null ? null : data.container(definitionId).orElse(null);
        String reason = null;
        if (!context.bound()) reason = "unbound";
        else if (!Objects.equals(asset.ownerId(), player.getUUID())) reason = "not_owner";
        else if (!asset.isActive()) reason = "invalid";
        else if (asset.isInvalid() || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        else if (container == null) reason = "unknown_container";
        return new ContainerEvaluation(instance, container, reason == null,
            reason == null ? "" : REASON + reason);
    }

    private static OptionEvaluation evaluateOption(ServerLevel level,
                                                    LoadingContext context,
                                                    ContainerEvaluation containerEval, String cargoGood) {
        String tradePointId = context.tradePointId();
        TradePointState pointState = TradePointDayProcessor.recoveredState(level,
            tradePointId);
        boolean soldHere = pointState.sale(cargoGood).isPresent();
        double stock = !soldHere ? 0.0D : TradePointInventoryService.outputUnits(
            level, tradePointId, cargoGood);
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation goodId = ResourceLocation.tryParse(cargoGood);
        ItemCargoOption good = data.good(goodId).orElse(null);
        String reason = null;
        int loadAmount = 0;
        int price = 0;
        String currencyId = "";
        double marketModifier = !soldHere ? 1.0D
            : TradePointPricingService.currentBuyModifier(level, tradePointId,
                cargoGood) * ManufacturerTradeService.signedBuyModifier(level,
                    tradePointId, containerEval.instance() == null ? null
                        : containerEval.instance().ownerId());

        if (!containerEval.selectable()) reason = keyPath(containerEval.reason());
        else if (!soldHere) reason = "not_sold";
        else if (good == null) reason = "unknown_good";
        else if (CargoLoadingRules.loadingReason(containerEval.instance(), goodId.toString()) != null)
            reason = CargoLoadingRules.loadingReason(containerEval.instance(), goodId.toString());
        else {
            CargoContainerInstance current = containerEval.instance();
            String currentType = current.hasCargo() ? current.load().cargoGood() : ItemCargoKey.NONE.id();
            int currentUnits = current.hasCargo() ? current.load().units() : 0;
            if (!CargoLoadingRules.acceptsCurrentLoad(currentType, currentUnits, cargoGood)) reason = "other_cargo_loaded";
            else {
                int capacity = CargoLoadingRules.equipment(containerEval.instance()).capacityFor(goodId.toString());
                int remaining = CargoLoadingRules.remainingCapacity(capacity, currentUnits);
                loadAmount = CargoLoadingRules.loadAmount(capacity, currentUnits, good.measure().availableNative(stock));
                if (remaining <= 0) reason = "container_full";
                else if (loadAmount <= 0) reason = "stock_empty";
                else {
                    currencyId = resolveCurrency(current, good);
                    price = good.measure().priceFor(Math.min(loadAmount,good.measure().transferStep()),
                        TradePointPricingService.baseUnitPrice(pointState,cargoGood,false),marketModifier);
                    if (price > 0 && currencyId.isBlank()) reason = "missing_currency";
                    else if (price > 0 && !CurrencyService.isValid(currencyId)) reason = "invalid_currency";
                }
            }
        }
        return new OptionEvaluation(good, currencyId, reason == null,
            reason == null ? "" : REASON + reason);
    }

    private static LoadingContext context(ServerLevel level,
                                          String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        return new LoadingContext(normalized, !normalized.isBlank()
            && TradePointRegistrationService.isActive(level, normalized));
    }

    private static String resolveCurrency(CargoContainerInstance asset, ItemCargoOption good) {
        if (asset.hasCargo() && !asset.load().settlementCurrencyId().isBlank()) return asset.load().settlementCurrencyId();
        return good.tradeCurrency().toString();
    }

    private static String keyPath(String translationKey) {
        return translationKey != null && translationKey.startsWith(REASON) ? translationKey.substring(REASON.length()) : "invalid";
    }
    private static String cargoName(String id) {
        return CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(id))
            .map(ItemCargoOption::displayName).orElse(id);
    }

    private record ContainerEvaluation(CargoContainerInstance instance,
                                       CargoContainerDefinition container,
                                       boolean selectable, String reason) {}
    private record OptionEvaluation(ItemCargoOption good, String currencyId,
                                    boolean selectable, String reason) {}
    private record LoadingContext(String tradePointId, boolean bound) {
        private LoadingContext {
            tradePointId = TradePointIds.normalize(tradePointId);
        }
    }
    public record Result(boolean success, Component message, int transferredUnits) {
        public Result(boolean success, Component message) { this(success, message, 0); }
        static Result success(Component message, int transferredUnits) {
            return new Result(true, message, Math.max(0, transferredUnits));
        }
        static Result failure(Component message) { return new Result(false, message, 0); }
    }
}
