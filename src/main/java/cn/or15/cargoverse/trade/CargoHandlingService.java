package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoHandlingTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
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

/** Server-authoritative scan, eligibility and unloading transaction for the cargo handling terminal. */
public final class CargoHandlingService {
    private static final String LANG = "screen.cargoverse.cargo_handling_terminal.reason.";

    private CargoHandlingService() {}

    public static Snapshot buildSnapshot(ServerPlayer player, CargoHandlingTerminalBlockEntity terminal) {
        if (player == null || terminal == null || !(player.level() instanceof ServerLevel level)) return Snapshot.EMPTY;
        terminal.scanNearbyShips(level);
        terminal.markUpdated();

        String tradePointId = terminal.getTradePointId();
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        List<CargoHandlingTerminalMenu.SupplyEntry> supplies = new ArrayList<>();
        for (String cargoGood : state.inputsCargoUnits().keySet()) {
            CargoGoodDefinition good = CargoDataReloadListener.INSTANCE.get().good(
                ResourceLocation.tryParse(cargoGood)).orElse(null);
            supplies.add(new CargoHandlingTerminalMenu.SupplyEntry(
                cargoGood, TradePointInventoryService.inputUnits(state, cargoGood),
                definition.inputCapacity(state.prosperityLevel()), good != null,
                good == null ? 0.0D : good.unitMass(), good == null ? 0 : good.baseValue(),
                TradePointPricingService.currentSellModifier(level, tradePointId, cargoGood),
                good == null ? "" : CurrencyService.displayName(good.tradeCurrency().toString()),
                good == null ? "" : CargoAffixHelper.serializeAffixIds(good.transportRequirements().stream()
                    .map(requirement -> requirement.id().toString()).toList())
            ));
        }

        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        List<CargoHandlingTerminalMenu.ContainerEntry> containers = new ArrayList<>();
        Map<Long, CargoStructurePreviewSnapshot> previews = new LinkedHashMap<>();
        for (CompoundTag candidate : terminal.getCandidates()) {
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L) continue;
            Evaluation evaluation = evaluate(level, player, terminal, repository.findById(shipId),
                candidate.getDouble("Distance"));
            containers.add(evaluation.entry());
            CargoContainerInstance asset = evaluation.instance();
            if (asset != null) previews.put(shipId, CargoStructurePreviewSnapshot.read(level, asset));
        }
        return new Snapshot(List.copyOf(supplies), List.copyOf(containers), Map.copyOf(previews));
    }

    public static Result tryUnload(ServerPlayer player, CargoHandlingTerminalBlockEntity terminal,
                                   long shipId, int requestedUnits) {
        if (player == null || terminal == null || shipId <= 0L || !(player.level() instanceof ServerLevel level)) {
            return Result.failure(Component.translatable(LANG + "not_found"));
        }
        terminal.scanNearbyShips(level);
        if (!containsCandidate(terminal, shipId)) return Result.failure(Component.translatable(LANG + "out_of_range"));

        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        Evaluation evaluation = evaluate(level, player, terminal, repository.findById(shipId), 0.0D);
        if (!evaluation.entry().eligible()) {
            return Result.failure(Component.translatable(evaluation.entry().reason()));
        }

        CargoContainerInstance asset = evaluation.instance();
        CargoLoad loaded = asset.load();
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, terminal.getTradePointId());
        TradePointState state = TradePointDayProcessor.recoveredState(level, terminal.getTradePointId());
        double marketRemaining = !state.inputsCargoUnits().containsKey(loaded.cargoGood()) ? 0.0D
            : Math.max(0.0D, definition.inputCapacity(state.prosperityLevel()) - TradePointInventoryService.inputUnits(state, loaded.cargoGood()));
        int units = CargoTransactionQuantity.unloading(requestedUnits, loaded.units(), marketRemaining);
        if (units <= 0) return Result.failure(Component.translatable(LANG + "inventory_full"));
        double integrityRatio = evaluation.entry().integrityRatio();
        int payout = safeRound(loaded.good().baseValuePerUnit() * (double) units
            * sellModifier(level, terminal.getTradePointId(), loaded.cargoGood()) * integrityRatio);
        if (payout > 0 && !CurrencyService.give(player, loaded.currencyId(), payout)) {
            return Result.failure(Component.translatable(LANG + "payment_failed"));
        }

        int prosperityExperience = safeRound(loaded.good().prosperityExperiencePerUnit() * units * integrityRatio);
        int licenseExperience = safeRound(loaded.good().licenseExperiencePerUnit() * units * integrityRatio);
        double soldMass = loaded.good().unitMass() * units;

        int remainingUnits = loaded.units() - units;
        CargoLoad remaining = remainingUnits <= 0 ? CargoLoad.EMPTY : new CargoLoad(
            loaded.good(), remainingUnits, loaded.integrity(), loaded.affixState(), loaded.settlementCurrencyId(),
            proportionalRemainingCost(loaded.acquisitionCost(), loaded.units(), remainingUnits), loaded.loadedGameTime(),
            loaded.status(), loaded.invalidReason(), loaded.statusSinceEpochMillis());
        repository.save(asset.withLoad(remaining));
        if (asset.physical() != null) {
            reassignMass(level, asset.physical(), evaluation.emptyMass() + remaining.cargoMass());
        }

        TradePointTransactionService.recordSale(level, terminal.getTradePointId(), loaded.cargoGood(), payout,
            prosperityExperience, units);
        CargoShippingLicenseSavedData.get(level).addExperience(player.getUUID(), licenseExperience);
        PlayerShippingStatsSavedData.get(level).recordSale(player.getUUID(), payout, integrityRatio, soldMass,
            level.getGameTime(), asset.createdGameTime(),
            ShippingStatsConfigReloadListener.INSTANCE.get().integrityScoreStep());
        return Result.success(Component.translatable("message.cargoverse.cargo_handling_terminal.unloaded",
            units, CurrencyService.displayName(loaded.currencyId()), payout), units);
    }

    /** Server-authoritative unloading entry used by the physical cargo unloader. */
    public static Result tryUnloadAtTradePoint(ServerPlayer player,
                                               String tradePointId,
                                               long containerId,
                                               int requestedUnits) {
        if (player == null || containerId <= 0L
            || !(player.level() instanceof ServerLevel level)) {
            return Result.failure(Component.translatable(LANG + "not_found"));
        }
        String pointId = TradePointIds.effective(tradePointId);
        if (!TradePointRegistrationService.isActive(level, pointId)) {
            return Result.failure(Component.translatable(LANG + "unbound"));
        }
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance asset = repository.findById(containerId);
        if (asset == null) return Result.failure(Component.translatable(LANG + "not_found"));
        if (!asset.ownerId().equals(player.getUUID())) {
            return Result.failure(Component.translatable(LANG + "not_owner"));
        }
        if (!asset.isActive() || asset.isInvalid() || asset.load().isInvalid()) {
            return Result.failure(Component.translatable(LANG + "invalid"));
        }
        if (!asset.hasCargo()) return Result.failure(Component.translatable(LANG + "empty"));
        CargoLoad loaded = asset.load();
        if (CargoDataReloadListener.INSTANCE.get().good(
            ResourceLocation.tryParse(loaded.goodId())).isEmpty()) {
            return Result.failure(Component.translatable(LANG + "unknown_good"));
        }
        if (!asset.container().supports(loaded.goodId())) {
            return Result.failure(Component.translatable(LANG + "incompatible_container"));
        }
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, pointId);
        TradePointState state = TradePointDayProcessor.recoveredState(level, pointId);
        if (!state.inputsCargoUnits().containsKey(loaded.cargoGood())) {
            return Result.failure(Component.translatable(LANG + "not_demanded"));
        }
        double marketRemaining = Math.max(0.0D,
            definition.inputCapacity(state.prosperityLevel())
                - TradePointInventoryService.inputUnits(state, loaded.cargoGood()));
        int units = CargoTransactionQuantity.unloading(requestedUnits,
            loaded.units(), marketRemaining);
        if (units <= 0) return Result.failure(Component.translatable(LANG + "inventory_full"));
        double integrityRatio = loaded.maxIntegrity() <= 0.0D
            ? 1.0D : loaded.integrityRatio();
        int payout = safeRound(loaded.good().baseValuePerUnit() * (double) units
            * sellModifier(level, pointId, loaded.cargoGood()) * integrityRatio);
        if (payout > 0 && loaded.currencyId().isBlank()) {
            return Result.failure(Component.translatable(LANG + "missing_currency"));
        }
        if (payout > 0 && !CurrencyService.isValid(loaded.currencyId())) {
            return Result.failure(Component.translatable(LANG + "invalid_currency"));
        }
        if (payout > 0 && !CurrencyService.give(player, loaded.currencyId(), payout)) {
            return Result.failure(Component.translatable(LANG + "payment_failed"));
        }

        int prosperityExperience = safeRound(
            loaded.good().prosperityExperiencePerUnit() * units * integrityRatio);
        int licenseExperience = safeRound(
            loaded.good().licenseExperiencePerUnit() * units * integrityRatio);
        double soldMass = loaded.good().unitMass() * units;
        int remainingUnits = loaded.units() - units;
        CargoLoad remaining = remainingUnits <= 0 ? CargoLoad.EMPTY : new CargoLoad(
            loaded.good(), remainingUnits, loaded.integrity(), loaded.affixState(),
            loaded.settlementCurrencyId(), proportionalRemainingCost(
                loaded.acquisitionCost(), loaded.units(), remainingUnits),
            loaded.loadedGameTime(), loaded.status(), loaded.invalidReason(),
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
            "message.cargoverse.cargo_handling_terminal.unloaded", units,
            CurrencyService.displayName(loaded.currencyId()), payout), units);
    }

    private static Evaluation evaluate(ServerLevel level, ServerPlayer player, CargoHandlingTerminalBlockEntity terminal,
                                       CargoContainerInstance instance, double distance) {
        if (instance == null) return disabled(instance, distance, "missing_runtime", 0.0D);
        CargoContainerInstance asset = instance;
        String containerId = asset.containerDefinitionId();
        String title = !asset.container().displayName().isBlank() ? asset.container().displayName()
            : "#" + asset.containerId();
        String cargoGood = asset.hasCargo() ? asset.load().cargoGood() : CargoGood.NONE.id();
        double emptyMass = asset.container().emptyMass();
        double ratio = asset.load().maxIntegrity() <= 0.0D ? 1.0D : asset.load().integrityRatio();
        int payout = !asset.hasCargo() ? 0 : safeRound(asset.load().baseSellPrice()
            * sellModifier(level, terminal.getTradePointId(), cargoGood) * ratio);
        String currencyName = asset.load().currencyId().isBlank() ? "" : CurrencyService.displayName(asset.load().currencyId());

        String reason = null;
        if (!terminal.isTradePointBound()) reason = "unbound";
        else if (!asset.ownerId().equals(player.getUUID())) reason = "not_owner";
        else if (!asset.isActive()) reason = "invalid";
        else if (asset.isInvalid() || asset.load().isInvalid()) reason = "invalid";
        else if (!asset.hasCargo()) reason = "empty";
        else if (CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(asset.load().goodId())).isEmpty()) reason = "unknown_good";
        else if (!asset.container().supports(asset.load().goodId())) reason = "incompatible_container";
        else {
            TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, terminal.getTradePointId());
            TradePointState state = TradePointDayProcessor.recoveredState(level, terminal.getTradePointId());
            if (!state.inputsCargoUnits().containsKey(cargoGood)) reason = "not_demanded";
            else {
                double current = TradePointInventoryService.inputUnits(state, cargoGood);
                double remaining = Math.max(0.0D, definition.inputCapacity(state.prosperityLevel()) - current);
                if (remaining <= 0.0001D) reason = "inventory_full";
                else if (payout > 0 && asset.load().currencyId().isBlank()) reason = "missing_currency";
                else if (payout > 0 && !CurrencyService.isValid(asset.load().currencyId())) reason = "invalid_currency";
            }
        }

        CargoHandlingTerminalMenu.ContainerEntry entry = new CargoHandlingTerminalMenu.ContainerEntry(
            asset.containerId(), containerId, title, cargoGood, asset.load().units(), asset.load().integrity(),
            asset.load().maxIntegrity(), payout, currencyName,
            asset.hasCargo() ? asset.container().capacityFor(asset.load().goodId()) : asset.container().capacity(),
            asset.container().emptyMass(), asset.totalMass(), asset.durability(), asset.maxDurability(),
            asset.hasCargo() ? asset.load().good().unitMass() : 0.0D,
            distance, reason == null, reason == null ? "" : LANG + reason
        );
        return new Evaluation(instance, emptyMass, entry);
    }

    private static Evaluation disabled(CargoContainerInstance instance, double distance, String reason,
                                       double emptyMass) {
        long shipId = instance == null ? -1L : instance.containerId();
        return new Evaluation(instance, emptyMass,
            new CargoHandlingTerminalMenu.ContainerEntry(shipId, "", "#" + shipId, "none", 0,
                0, 0, 0, "", 0, emptyMass, emptyMass, 0, 0, 0,
                distance, false, LANG + reason));
    }

    private static double sellModifier(ServerLevel level, String tradePointId, String cargoGood) {
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        return TradePointDayProcessor.recoveredState(level,tradePointId).inputsCargoUnits().containsKey(cargoGood)
            ? TradePointPricingService.currentSellModifier(level, tradePointId, cargoGood) : 1.0D;
    }

    private static boolean containsCandidate(CargoHandlingTerminalBlockEntity terminal, long shipId) {
        return terminal.getCandidates().stream().anyMatch(tag -> tag.getLong("ShipId") == shipId);
    }

    private static void reassignMass(ServerLevel level, CargoPhysicalState physical, double mass) {
        if (physical.origin() == null || physical.sizeX() <= 0 || physical.sizeY() <= 0 || physical.sizeZ() <= 0) return;
        long volume = (long) physical.sizeX() * physical.sizeY() * physical.sizeZ();
        if (volume > 65_536L) return;
        List<BlockPos> positions = new ArrayList<>((int) volume);
        for (int x = 0; x < physical.sizeX(); x++) for (int y = 0; y < physical.sizeY(); y++)
            for (int z = 0; z < physical.sizeZ(); z++) positions.add(physical.origin().offset(x, y, z));
        CargoMassPlaceholderHelper.assign(level, positions, mass);
    }

    private static int proportionalRemainingCost(int totalCost, int totalUnits, int remainingUnits) {
        if (totalCost <= 0 || totalUnits <= 0 || remainingUnits <= 0) return 0;
        return safeRound(totalCost * (remainingUnits / (double) totalUnits));
    }

    private static int safeRound(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }

    public record Snapshot(List<CargoHandlingTerminalMenu.SupplyEntry> supplies,
                           List<CargoHandlingTerminalMenu.ContainerEntry> containers,
                           Map<Long, CargoStructurePreviewSnapshot> previews) {
        static final Snapshot EMPTY = new Snapshot(List.of(), List.of(), Map.of());
    }
    private record Evaluation(CargoContainerInstance instance, double emptyMass,
                              CargoHandlingTerminalMenu.ContainerEntry entry) {}
    public record Result(boolean success, Component message, int transferredUnits) {
        public Result(boolean success, Component message) { this(success, message, 0); }
        static Result success(Component message, int transferredUnits) {
            return new Result(true, message, Math.max(0, transferredUnits));
        }
        static Result failure(Component message) { return new Result(false, message, 0); }
    }
}
