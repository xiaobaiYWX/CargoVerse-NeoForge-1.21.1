package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoLoadingTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoAffixDefinition;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoAffixDefinitionParser;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoGoodSnapshot;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.cargo.CargoAffixSerialization;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoLoadingTerminalMenu;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.physics.CargoMassPlaceholderHelper;
import net.minecraft.core.BlockPos;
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
import java.util.Optional;

/** Server-authoritative good options and loading transaction. */
public final class CargoLoadingService {
    private static final String REASON = "screen.cargoverse.cargo_loading_terminal.reason.";

    private CargoLoadingService() {}

    public static Snapshot buildSnapshot(ServerPlayer player, CargoLoadingTerminalBlockEntity terminal) {
        if (player == null || terminal == null || !(player.level() instanceof ServerLevel level)) return Snapshot.EMPTY;
        terminal.scanNearbyShips(level);
        terminal.markUpdated();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        List<CargoLoadingTerminalMenu.ContainerEntry> containers = new ArrayList<>();
        List<CargoLoadingTerminalMenu.LoadOption> options = new ArrayList<>();
        Map<Long, CargoStructurePreviewSnapshot> previews = new LinkedHashMap<>();
        for (String cargoGood : outputGoods(level, terminal.getTradePointId())) {
            options.add(goodCatalogOption(level, terminal, cargoGood));
        }
        for (CompoundTag candidate : terminal.getCandidates()) {
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L) continue;
            ContainerEvaluation evaluation = evaluateContainer(level, player, terminal, repository.findById(shipId),
                candidate.getDouble("Distance"));
            containers.add(evaluation.entry());
            if (evaluation.instance() != null) {
                previews.put(shipId, CargoStructurePreviewSnapshot.read(level, evaluation.instance()));
            }
            for (String cargoGood : outputGoods(level, terminal.getTradePointId())) {
                options.add(evaluateOption(level, player, terminal, evaluation, cargoGood).entry());
            }
        }
        return new Snapshot(List.copyOf(containers), List.copyOf(options), Map.copyOf(previews));
    }

    private static CargoLoadingTerminalMenu.LoadOption goodCatalogOption(ServerLevel level,
                                                                              CargoLoadingTerminalBlockEntity terminal,
                                                                              String cargoGood) {
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(level, terminal.getTradePointId());
        TradePointState pointState = TradePointDayProcessor.recoveredState(level, terminal.getTradePointId());
        boolean soldHere = pointState.outputCargoUnits().containsKey(cargoGood);
        double stock = !soldHere ? 0.0D
            : TradePointInventoryService.outputUnits(level, terminal.getTradePointId(), cargoGood);
        double maxStock = !soldHere ? 0.0D : tradePoint.outputCapacity(pointState.prosperityLevel());
        CargoGoodDefinition good = CargoDataReloadListener.INSTANCE.get().good(
            ResourceLocation.tryParse(cargoGood)).orElse(null);
        double modifier = !soldHere ? 1.0D
            : TradePointPricingService.currentBuyModifier(level, terminal.getTradePointId(), cargoGood);
        return new CargoLoadingTerminalMenu.LoadOption(
            0L, cargoGood, stock, maxStock, 0, 0,
            good == null ? "" : CurrencyService.displayName(good.tradeCurrency().toString()),
            good == null ? 0.0D : good.unitMass(), good == null ? 0 : good.baseValue(),
            modifier, good == null ? 0.0D : good.baseIntegrity(),
            good == null ? "" : CargoAffixHelper.serializeAffixIds(good.transportRequirements().stream()
                .map(value -> value.id().toString()).toList()), false, ""
        );
    }

    public static Result tryLoad(ServerPlayer player, CargoLoadingTerminalBlockEntity terminal,
                                 long shipId, String requestedCargoGood, int requestedUnits) {
        if (player == null || terminal == null || shipId <= 0L || !(player.level() instanceof ServerLevel level))
            return Result.failure(Component.translatable(REASON + "not_found"));
        String cargoGood = CargoGood.normalize(requestedCargoGood);
        terminal.scanNearbyShips(level);
        if (!containsCandidate(terminal, shipId)) return Result.failure(Component.translatable(REASON + "out_of_range"));

        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        ContainerEvaluation containerEval = evaluateContainer(level, player, terminal,
            repository.findById(shipId), 0.0D);
        OptionEvaluation option = evaluateOption(level, player, terminal, containerEval, cargoGood);
        if (!option.entry().selectable()) return Result.failure(Component.translatable(option.entry().reason()));

        CargoContainerInstance asset = containerEval.instance();
        CargoLoad previousLoad = asset.load();
        int currentUnits = asset.hasCargo() ? previousLoad.units() : 0;
        int capacity = asset.container().capacityFor(option.good().id().toString());
        CargoTransactionQuantity.Loading quantity = CargoTransactionQuantity.loading(
            requestedUnits, option.entry().availableStock(), CargoLoadingRules.remainingCapacity(capacity, currentUnits));
        if (quantity.effectiveUnits() <= 0) return Result.failure(Component.translatable(REASON + "stock_empty"));
        if (quantity.overloaded()) return Result.failure(Component.translatable(REASON + "overload"));
        int addedUnits = quantity.effectiveUnits();
        int totalUnits = asset.hasCargo() ? previousLoad.units() + addedUnits : addedUnits;
        int transactionPrice = safeRound(option.good().baseValue() * (double) addedUnits
            * TradePointPricingService.currentBuyModifier(level, terminal.getTradePointId(), cargoGood));
        CurrencyService.PaymentResult payment = CurrencyService.take(player, option.currencyId(), transactionPrice);
        if (!payment.success()) return Result.failure(Component.translatable(REASON + "insufficient_funds"));
        if (!TradePointInventoryService.consumeOutputUnits(level, terminal.getTradePointId(), cargoGood, addedUnits)) {
            payment.receipt().refund();
            return Result.failure(Component.translatable(REASON + "stock_changed"));
        }

        try {
            CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
            CargoDataSet.ResolvedContainerStats stats = data.resolveContainer(containerEval.container().id(), option.good().id())
                .orElseThrow(() -> new IllegalStateException("Missing resolved container stats"));
            List<CargoAffixDefinition> affixes = resolveAffixes(data, containerEval.container(), option.good());
            String affixIds = CargoAffixHelper.serializeAffixIds(affixes.stream().map(value -> value.id().getPath()).toList());
            double previousRatio = asset.hasCargo() ? containerEval.entry().integrityRatio() : 1.0D;
            double integrityRatio = CargoLoadingRules.blendedIntegrityRatio(
                asset.hasCargo() ? previousLoad.units() : 0, previousRatio, addedUnits);
            double maxIntegrity = option.good().baseIntegrity();
            double integrity = maxIntegrity * integrityRatio;
            double targetMass = stats.emptyMass() + option.good().unitMass() * totalUnits;
            int baseTotal = safeRound(option.good().baseValue() * (double) totalUnits);
            int purchaseTotal = saturatedAdd(previousLoad.isEmpty() ? 0 : previousLoad.purchasePrice(), transactionPrice);
            CompoundTag affixState = asset.hasCargo()
                ? previousLoad.affixState()
                : initialAffixState(level, affixes);
            CargoGoodSnapshot goodSnapshot = new CargoGoodSnapshot(
                option.good().id().toString(), option.good().displayName(),
                option.good().unitMass(), option.good().baseValue(),
                option.good().licenseExperiencePerUnit(), option.good().prosperityExperiencePerUnit(),
                option.good().baseIntegrity(), affixIds, CargoAffixSerialization.encode(affixes));
            CargoLoad loaded = new CargoLoad(
                goodSnapshot, totalUnits, integrity, affixState, option.currencyId(), purchaseTotal,
                previousLoad.isEmpty() ? level.getGameTime() : previousLoad.loadedGameTime(), "active", "", 0L);
            repository.save(asset.withLoad(loaded));
            if (containerEval.instance().physical() != null) {
                CargoPhysicalState physical = containerEval.instance().physical();
                try {
                    reassignMass(level, physical, targetMass);
                } catch (RuntimeException massError) {
                    CargoVerseMod.LOGGER.warn("Loaded ship {} but could not refresh its physical mass", shipId, massError);
                }
            }
            payment.receipt().complete();
            TradePointTransactionService.recordPurchase(level, terminal.getTradePointId(), cargoGood, transactionPrice, addedUnits);
            return Result.success(Component.translatable("message.cargoverse.cargo_loading_terminal.loaded",
                addedUnits, cargoName(cargoGood), option.entry().currencyName(), transactionPrice), addedUnits);
        } catch (RuntimeException exception) {
            payment.receipt().refund();
            TradePointInventoryService.restoreOutputUnits(level, terminal.getTradePointId(), cargoGood, addedUnits);
            CargoVerseMod.LOGGER.error("Failed to load cargo {} into ship {}", cargoGood, shipId, exception);
            return Result.failure(Component.translatable(REASON + "transaction_failed"));
        }
    }

    private static ContainerEvaluation evaluateContainer(ServerLevel level, ServerPlayer player,
                                                          CargoLoadingTerminalBlockEntity terminal,
                                                          CargoContainerInstance instance,
                                                          double distance) {
        if (instance == null) return missingContainer(instance, distance, "missing_runtime");
        CargoContainerInstance asset = instance;
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation definitionId = ResourceLocation.tryParse(asset.containerDefinitionId());
        CargoContainerDefinition container = definitionId == null ? null : data.container(definitionId).orElse(null);
        String reason = null;
        if (!terminal.isTradePointBound()) reason = "unbound";
        else if (!Objects.equals(asset.ownerId(), player.getUUID())) reason = "not_owner";
        else if (!asset.isActive()) reason = "invalid";
        else if (asset.isInvalid() || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        else if (container == null) reason = "unknown_container";
        String type = asset.hasCargo() ? asset.load().cargoGood() : CargoGood.NONE.id();
        int capacity = 0;
        if (asset.hasCargo()) capacity = asset.container().capacityFor(asset.load().goodId());
        else capacity = asset.container().capacity();
        String title = !asset.container().displayName().isBlank() ? asset.container().displayName()
            : container == null ? "#" + asset.containerId() : container.id().getPath();
        CargoLoadingTerminalMenu.ContainerEntry entry = new CargoLoadingTerminalMenu.ContainerEntry(
            asset.containerId(), container == null ? "" : container.id().toString(), title, type,
            asset.load().units(), capacity, asset.load().integrity(), asset.load().maxIntegrity(),
            asset.container().emptyMass(), asset.totalMass(), asset.durability(), asset.maxDurability(), distance,
            reason == null, reason == null ? "" : REASON + reason
        );
        return new ContainerEvaluation(instance, container, entry);
    }

    private static OptionEvaluation evaluateOption(ServerLevel level, ServerPlayer player,
                                                    CargoLoadingTerminalBlockEntity terminal,
                                                    ContainerEvaluation containerEval, String cargoGood) {
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(level, terminal.getTradePointId());
        TradePointState pointState = TradePointDayProcessor.recoveredState(level, terminal.getTradePointId());
        boolean soldHere = pointState.outputCargoUnits().containsKey(cargoGood);
        double stock = !soldHere ? 0.0D : TradePointInventoryService.outputUnits(level, terminal.getTradePointId(), cargoGood);
        double maxStock = !soldHere ? 0.0D : tradePoint.outputCapacity(pointState.prosperityLevel());
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        ResourceLocation goodId = ResourceLocation.tryParse(cargoGood);
        CargoGoodDefinition good = data.good(goodId).orElse(null);
        String reason = null;
        int loadAmount = 0;
        int price = 0;
        String currencyId = "";
        String currencyName = "";
        double marketModifier = !soldHere ? 1.0D
            : TradePointPricingService.currentBuyModifier(level, terminal.getTradePointId(), cargoGood);

        if (!containerEval.entry().selectable()) reason = keyPath(containerEval.entry().reason());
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
                    currencyName = currencyId.isBlank() ? "" : CurrencyService.displayName(currencyId);
                    if (price > 0 && currencyId.isBlank()) reason = "missing_currency";
                    else if (price > 0 && !CurrencyService.isValid(currencyId)) reason = "invalid_currency";
                }
            }
        }
        CargoLoadingTerminalMenu.LoadOption entry = new CargoLoadingTerminalMenu.LoadOption(
            containerEval.entry().shipId(), cargoGood, stock, maxStock, reason == null ? loadAmount : 0,
            reason == null ? price : 0, currencyName,
            good == null ? 0.0D : good.unitMass(), good == null ? 0 : good.baseValue(),
            marketModifier, good == null ? 0.0D : good.baseIntegrity(),
            good == null ? "" : CargoAffixHelper.serializeAffixIds(good.transportRequirements().stream()
                .map(value -> value.id().toString()).toList()),
            reason == null, reason == null ? "" : REASON + reason
        );
        return new OptionEvaluation(good, currencyId, entry);
    }

    private static List<String> outputGoods(ServerLevel level, String tradePointId) {
        return List.copyOf(TradePointDayProcessor.recoveredState(level, tradePointId).outputCargoUnits().keySet());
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

    private static Optional<CargoContainerDefinition> findContainer(CargoDataSet data, String template) {
        if (template == null || template.isBlank()) return Optional.empty();
        return data.containers().stream().filter(value -> value.template().toString().equals(template)).findFirst();
    }

    private static ContainerEvaluation missingContainer(CargoContainerInstance instance,
                                                        double distance, String reason) {
        long id = instance == null ? -1L : instance.containerId();
        return new ContainerEvaluation(instance, null, new CargoLoadingTerminalMenu.ContainerEntry(
            id, "", "#" + id, CargoGood.NONE.id(), 0, 0, 0, 0,
            0, 0, 0, 0, distance, false, REASON + reason));
    }

    private static boolean containsCandidate(CargoLoadingTerminalBlockEntity terminal, long shipId) {
        return terminal.getCandidates().stream().anyMatch(tag -> tag.getLong("ShipId") == shipId);
    }

    private static void reassignMass(ServerLevel level, CargoPhysicalState physical, double targetMass) {
        if (physical.origin() == null || physical.sizeX() <= 0 || physical.sizeY() <= 0 || physical.sizeZ() <= 0) return;
        long volume = (long) physical.sizeX() * physical.sizeY() * physical.sizeZ();
        if (volume > 65_536L) return;
        List<BlockPos> positions = new ArrayList<>((int) volume);
        for (int x = 0; x < physical.sizeX(); x++) for (int y = 0; y < physical.sizeY(); y++)
            for (int z = 0; z < physical.sizeZ(); z++) positions.add(physical.origin().offset(x, y, z));
        CargoMassPlaceholderHelper.assign(level, positions, targetMass);
    }

    private static int safeRound(double value) {
        return !Double.isFinite(value) || value <= 0.0D ? 0
            : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }
    private static int saturatedAdd(int a, int b) {
        long value = (long) Math.max(0, a) + Math.max(0, b);
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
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

    public record Snapshot(List<CargoLoadingTerminalMenu.ContainerEntry> containers,
                           List<CargoLoadingTerminalMenu.LoadOption> options,
                           Map<Long, CargoStructurePreviewSnapshot> previews) {
        static final Snapshot EMPTY = new Snapshot(List.of(), List.of(), Map.of());
    }
    private record ContainerEvaluation(CargoContainerInstance instance,
                                       CargoContainerDefinition container,
                                       CargoLoadingTerminalMenu.ContainerEntry entry) {}
    private record OptionEvaluation(CargoGoodDefinition good, String currencyId,
                                    CargoLoadingTerminalMenu.LoadOption entry) {}
    public record Result(boolean success, Component message, int transferredUnits) {
        public Result(boolean success, Component message) { this(success, message, 0); }
        static Result success(Component message, int transferredUnits) {
            return new Result(true, message, Math.max(0, transferredUnits));
        }
        static Result failure(Component message) { return new Result(false, message, 0); }
    }
}
