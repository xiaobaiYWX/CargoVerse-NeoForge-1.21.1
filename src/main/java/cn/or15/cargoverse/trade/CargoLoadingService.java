package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoAffixDefinition;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoAffixDefinitionParser;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.CargoGoodSnapshot;
import cn.or15.cargoverse.cargo.CargoAffixSerialization;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
            || !(player.level() instanceof ServerLevel level)) {
            return Result.failure(Component.translatable(REASON + "not_found"));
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

        String cargoGood = CargoGood.normalize(requestedCargoGood);
        ResourceLocation goodId = ResourceLocation.tryParse(cargoGood);
        CargoGoodDefinition good = goodId == null ? null
            : data.good(goodId).orElse(null);
        if (good == null) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.unknown_good",
                requestedCargoGood));
        }
        if (!asset.container().supports(good.id().toString())) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.incompatible",
                cargoGood, containerId));
        }

        CargoLoad previousLoad = asset.load();
        String currentGood = asset.hasCargo() ? previousLoad.cargoGood()
            : CargoGood.NONE.id();
        int currentUnits = asset.hasCargo() ? previousLoad.units() : 0;
        if (!CargoLoadingRules.acceptsCurrentLoad(currentGood, currentUnits,
            cargoGood)) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.other_cargo_loaded",
                currentGood));
        }

        int capacity = asset.container().capacityFor(cargoGood);
        int remaining = CargoLoadingRules.remainingCapacity(capacity,
            currentUnits);
        if (remaining <= 0) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.full", containerId));
        }
        if (requestedUnits > remaining) {
            return Result.failure(Component.translatable(
                "command.cargoverse.container.add.overload", requestedUnits,
                remaining));
        }

        CargoContainerInstance updated;
        try {
            data.resolveContainer(container.id(), good.id()).orElseThrow(
                () -> new IllegalStateException(
                    "Missing resolved container stats"));
            List<CargoAffixDefinition> affixes = resolveAffixes(data, container,
                good);
            String affixIds = CargoAffixHelper.serializeAffixIds(affixes.stream()
                .map(value -> value.id().getPath()).toList());
            CompoundTag affixState = asset.hasCargo()
                ? previousLoad.affixState() : initialAffixState(level, affixes);
            CargoGoodSnapshot goodSnapshot = new CargoGoodSnapshot(
                good.id().toString(), good.displayName(), good.unitMass(),
                good.baseValue(), good.licenseExperiencePerUnit(),
                good.prosperityExperiencePerUnit(), good.baseIntegrity(),
                affixIds, CargoAffixSerialization.encode(affixes));
            String currencyId = asset.hasCargo()
                && !previousLoad.settlementCurrencyId().isBlank()
                ? previousLoad.settlementCurrencyId()
                : good.tradeCurrency().toString();
            double previousRatio = asset.hasCargo()
                ? previousLoad.integrityRatio() : 1.0D;
            double integrityRatio = CargoLoadingRules.blendedIntegrityRatio(
                currentUnits, previousRatio, requestedUnits);
            CargoLoad loaded = CargoLoadMutation.append(previousLoad,
                goodSnapshot, requestedUnits, integrityRatio, affixState,
                currencyId, 0, level.getGameTime());
            updated = asset.withLoad(loaded);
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
            "command.cargoverse.container.add.success", requestedUnits,
            good.displayName(), containerId), requestedUnits);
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
        String cargoGood = CargoGood.normalize(requestedCargoGood);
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
                                      CargoGoodDefinition good,
                                      String currencyId,
                                      int requestedUnits) {
        String cargoGood = good.id().toString();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);

        CargoLoad previousLoad = asset.load();
        int currentUnits = asset.hasCargo() ? previousLoad.units() : 0;
        int capacity = asset.container().capacityFor(good.id().toString());
        CargoTransactionQuantity.Loading quantity = CargoTransactionQuantity.loading(
            requestedUnits, TradePointInventoryService.outputUnits(level,
                tradePointId, cargoGood),
            CargoLoadingRules.remainingCapacity(capacity, currentUnits));
        if (quantity.effectiveUnits() <= 0) return Result.failure(Component.translatable(REASON + "stock_empty"));
        if (quantity.overloaded()) return Result.failure(Component.translatable(REASON + "overload"));
        int addedUnits = quantity.effectiveUnits();
        int transactionPrice = safeRound(good.baseValue() * (double) addedUnits
            * TradePointPricingService.currentBuyModifier(level, tradePointId,
                cargoGood)
            * ManufacturerTradeService.signedBuyModifier(level, tradePointId,
                player.getUUID()));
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
            if (!TradePointInventoryService.consumeOutputUnits(level,
                tradePointId, cargoGood, addedUnits)) {
                return Result.failure(Component.translatable(REASON + "stock_changed"));
            }
            transaction.addCompensation("load.output_stock_consumed",
                () -> pointData.put(previousPoint));

            CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
            data.resolveContainer(container.id(), good.id()).orElseThrow(
                () -> new IllegalStateException("Missing resolved container stats"));
            List<CargoAffixDefinition> affixes = resolveAffixes(data, container,
                good);
            String affixIds = CargoAffixHelper.serializeAffixIds(affixes.stream().map(value -> value.id().getPath()).toList());
            double previousRatio = asset.hasCargo()
                ? asset.load().integrityRatio() : 1.0D;
            double integrityRatio = CargoLoadingRules.blendedIntegrityRatio(
                asset.hasCargo() ? previousLoad.units() : 0, previousRatio, addedUnits);
            CompoundTag affixState = asset.hasCargo()
                ? previousLoad.affixState()
                : initialAffixState(level, affixes);
            CargoGoodSnapshot goodSnapshot = new CargoGoodSnapshot(
                good.id().toString(), good.displayName(), good.unitMass(),
                good.baseValue(), good.licenseExperiencePerUnit(),
                good.prosperityExperiencePerUnit(), good.baseIntegrity(),
                affixIds, CargoAffixSerialization.encode(affixes));
            CargoLoad loaded = CargoLoadMutation.append(previousLoad,
                goodSnapshot, addedUnits, integrityRatio, affixState,
                currencyId, transactionPrice, level.getGameTime());
            updated = asset.withLoad(loaded);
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
                CargoTradeCareerStatistics.recordPurchase(careerStatistics,
                    player.getUUID(), completedLeg, tradePointId,
                    transactionPrice);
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
        boolean soldHere = pointState.resourceCatalog().sale(cargoGood).isPresent();
        double stock = !soldHere ? 0.0D : TradePointInventoryService.outputUnits(
            level, tradePointId, cargoGood);
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation goodId = ResourceLocation.tryParse(cargoGood);
        CargoGoodDefinition good = data.good(goodId).orElse(null);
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
        else if (!containerEval.instance().container().supports(goodId.toString())) reason = "incompatible_container";
        else {
            CargoContainerInstance current = containerEval.instance();
            String currentType = current.hasCargo() ? current.load().cargoGood() : CargoGood.NONE.id();
            int currentUnits = current.hasCargo() ? current.load().units() : 0;
            if (!CargoLoadingRules.acceptsCurrentLoad(currentType, currentUnits, cargoGood)) reason = "other_cargo_loaded";
            else {
                int capacity = containerEval.instance().container().capacityFor(goodId.toString());
                int remaining = CargoLoadingRules.remainingCapacity(capacity, currentUnits);
                loadAmount = CargoLoadingRules.loadAmount(capacity, currentUnits, stock);
                if (remaining <= 0) reason = "container_full";
                else if (stock < 1.0D || loadAmount <= 0) reason = "stock_empty";
                else {
                    currencyId = resolveCurrency(current, good);
                    price = safeRound(good.baseValue() * (double) loadAmount * marketModifier);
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

    private static String resolveCurrency(CargoContainerInstance asset, CargoGoodDefinition good) {
        if (asset.hasCargo() && !asset.load().settlementCurrencyId().isBlank()) return asset.load().settlementCurrencyId();
        return good.tradeCurrency().toString();
    }

    private static List<CargoAffixDefinition> resolveAffixes(CargoDataSet data,
                                                             CargoContainerDefinition container,
                                                             CargoGoodDefinition good) {
        ManufacturerDefinition manufacturer = data.manufacturer(container.manufacturer())
            .orElseThrow(() -> new IllegalStateException("Missing manufacturer"));
        Map<ResourceLocation, CargoAffixSpec> specs = new LinkedHashMap<>();
        good.transportRequirements().forEach(value -> specs.put(value.id(), value));
        manufacturer.containerTraits().specialDesigns().forEach(specs::remove);
        container.specialDesigns().forEach(specs::remove);
        manufacturer.containerTraits().designDefects().forEach(value -> specs.put(value.id(), value));
        container.designDefects().forEach(value -> specs.put(value.id(), value));
        List<CargoAffixDefinition> definitions = new ArrayList<>();
        for (CargoAffixSpec spec : specs.values()) {
            definitions.add(CargoAffixDefinitionParser.parse(container.id(), spec));
        }
        return List.copyOf(definitions);
    }

    private static CompoundTag initialAffixState(ServerLevel level, List<CargoAffixDefinition> affixes) {
        CompoundTag root = new CompoundTag();
        for (CargoAffixDefinition affix : affixes) {
            if (!"time_limit".equals(affix.type())) continue;
            CompoundTag state = new CompoundTag();
            state.putLong("deadlineGameTime", saturatedAdd(level.getGameTime(),
                Math.max(20, affix.paramAsInt("time_limit_ticks", 24000))));
            root.put(affix.id().toString(), state);
        }
        return root;
    }

    private static int safeRound(double value) {
        return !Double.isFinite(value) || value <= 0.0D ? 0
            : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }
    private static long saturatedAdd(long a, long b) {
        return b > 0L && a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }
    private static String keyPath(String translationKey) {
        return translationKey != null && translationKey.startsWith(REASON) ? translationKey.substring(REASON.length()) : "invalid";
    }
    private static String cargoName(String id) {
        return CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(id))
            .map(CargoGoodDefinition::displayName).orElse(id);
    }

    private record ContainerEvaluation(CargoContainerInstance instance,
                                       CargoContainerDefinition container,
                                       boolean selectable, String reason) {}
    private record OptionEvaluation(CargoGoodDefinition good, String currencyId,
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
