package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket.ManufacturerExperience;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable.Demand;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Consumes cargo for a station's active supply round without entering the market settlement path. */
public final class TradePointSupplyService {
    private static final String LANG = "trade_point.cargoverse.supply.";

    private TradePointSupplyService() {}

    public static List<Demand> demands(TradePointDefinition definition, TradePointState state) {
        if (definition.supplyTable() == null) return List.of();
        var configured = definition.supplyTable().demandsAt(state.prosperityLevel(), definition.manufacturer() != null);
        if (configured.isEmpty()) return List.of();
        return state.supply().demands().isEmpty() ? configured : state.supply().demands();
    }

    public static double progress(TradePointDefinition definition, TradePointState state) {
        return demands(definition, state).stream().mapToDouble(row -> state.supply().delivered(row) / (double) row.target())
            .average().orElse(0);
    }

    public static int remaining(ServerLevel level, String point, String cargoGood) {
        var station = station(level, point);
        if (station == null) return 0;
        return station.demands().stream().filter(row -> row.cargoGood().toString().equals(cargoGood))
            .findFirst().map(row -> row.target() - station.state().supply().delivered(row)).orElse(0);
    }

    public static List<Requirement> requirements(ServerLevel level, String point) {
        var station = station(level, point);
        return station == null ? List.of() : station.demands().stream()
            .map(demand -> new Requirement(demand, station.state().supply().delivered(demand))).toList();
    }

    public record Requirement(Demand demand, int delivered) {}

    static CargoTransferPreview preview(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        var candidate = candidate(player, level, draft);
        if (candidate == null) return null;
        var asset = candidate.asset();
        var load = asset.load();
        var content = load.content();
        var measure = content.measure();
        int units = candidate.units();
        var demand = candidate.demand();
        var experience = manufacturerExperience(player, level, candidate);
        String reason = candidate.reason();
        Component status = Component.translatable(LANG + (reason == null ? "ready" : reason));
        return new CargoTransferPreview(draft.operation(), load.goodId(), content.displayName(), units,
            content.transport().massFor(units), load.units(), content.capacityIn(asset.container()), -units, 0, 0, "",
            "", CargoTransferOrderPacket.Metric.SUPPLY_REMAINING, candidate.remaining(), -units,
            demand == null ? 0 : demand.target(), 0, 0, 0, 0, 0, 0, reason == null, status,
            CargoDataReloadListener.INSTANCE.revision(), measure.transferStep())
            .withProjection(candidate.station().state().prosperityLevel() + ":" + candidate.station().state().supply().generation()
                + ":" + (demand == null ? "" : demand.id()), experience);
    }

    private static ManufacturerExperience manufacturerExperience(ServerPlayer player, ServerLevel level, Candidate candidate) {
        var id = candidate.station().definition().manufacturer();
        if (id == null) return ManufacturerExperience.NONE;
        var manufacturer = CargoDataReloadListener.INSTANCE.get().manufacturer(id).orElse(null);
        if (manufacturer == null) return ManufacturerExperience.NONE;
        double points = PlayerShippingProfileSavedData.get(level).manufacturerReputation(player.getUUID(), id);
        var reputation = manufacturer.reputation();
        int next = reputation.levelFor(points).level() + 1;
        double nextPoints = next < reputation.levels().size() ? reputation.levels().get(next).requiredPoints() : 0;
        return new ManufacturerExperience(manufacturer.code(), points, candidate.reputationGain(), nextPoints);
    }

    static CargoTransferBackend.Outcome commit(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        return CargoTradeSerialExecutor.execute(level, () -> {
            var candidate = candidate(player, level, draft);
            if (candidate == null || candidate.reason() != null) return outcome(false, "changed");
            var station = candidate.station();
            var state = station.state();
            var asset = candidate.asset();
            var demand = candidate.demand();
            int units = candidate.units();
            var supply = state.supply().accept(station.demands(), demand, units);
            int prosperity = state.prosperityLevel();
            if (supply.complete()) {
                if (prosperity < station.definition().maxProsperityLevel()) prosperity++;
                supply = supply.advance();
            }
            var updatedState = state.withSupply(prosperity, supply);
            var updatedAsset = asset.withLoad(CargoLoadMutation.remove(asset.load(), units));
            var economy = TradePointEconomySavedData.get(level);
            var repository = CargoInstanceRepository.get(level);
            var profiles = PlayerShippingProfileSavedData.get(level);
            var manufacturer = station.definition().manufacturer();
            double gain = candidate.reputationGain();
            try (var transaction = new CargoTradeTransaction()) {
                transaction.apply("supply.asset", () -> repository.save(updatedAsset), () -> repository.save(asset));
                transaction.apply("supply.station", () -> {
                    economy.put(updatedState);
                    if (economy.currentState(draft.tradePointId()) != updatedState)
                        throw new IllegalStateException("Supply progress was not saved");
                }, () -> economy.put(state));
                ManufacturerTradeService.recordDiscovery(transaction, level, draft.tradePointId(), player.getUUID(), "supply.discovery");
                if (gain > 0) {
                    double prior = profiles.manufacturerReputation(player.getUUID(), manufacturer);
                    transaction.apply("supply.reputation",
                        () -> profiles.addManufacturerReputation(player.getUUID(), manufacturer, gain),
                        () -> profiles.setManufacturerReputation(player.getUUID(), manufacturer, prior));
                }
                transaction.afterCommit(() -> CargoPhysicalRefreshService.scheduleAfterTransaction(level, updatedAsset));
                transaction.commit();
            } catch (RuntimeException failure) {
                CargoVerseMod.LOGGER.error("Could not commit supply at station {}", draft.tradePointId(), failure);
                return outcome(false, "changed");
            }
            return outcome(true, prosperity > state.prosperityLevel() ? "upgraded"
                : updatedState.supply().generation() != state.supply().generation() ? "round_complete" : "submitted");
        });
    }

    static CargoTransferOrderPacket result(CargoTransferOrderDraft draft, UUID token, CargoTransferPreview before, Component message) {
        return before.unavailable(message).packet(draft.terminalPos(), token, CargoTransferOrderPacket.Phase.RESULT);
    }

    private static Candidate candidate(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (!(level.getBlockEntity(draft.terminalPos()) instanceof CargoUnloaderBlockEntity terminal)
            || !terminal.isSupply() || !terminal.getTradePointId().equals(draft.tradePointId())) return null;
        var asset = terminal.selectedContainer(level);
        if (asset == null || asset.containerId() != draft.containerId() || !asset.hasCargo()
            || asset.load().content() == null || !asset.load().goodId().equals(draft.cargoGood())) return null;
        var station = station(level, draft.tradePointId());
        if (station == null) return null;
        var demand = station.demands().stream().filter(row -> row.cargoGood().toString().equals(draft.cargoGood()))
            .findFirst().orElse(null);
        int remaining = demand == null ? 0 : demand.target() - station.state().supply().delivered(demand);
        String reason = !asset.ownerId().equals(player.getUUID()) ? "not_owner"
            : !asset.isActive() || asset.isInvalid() || asset.load().isInvalid() ? "invalid"
            : station.demands().isEmpty() ? "unavailable"
            : demand == null ? "not_demanded" : remaining == 0 ? "fulfilled" : null;
        int units = reason == null ? asset.load().content().measure().transferableAmount(draft.requestedUnits(), asset.load().units(), remaining) : 0;
        return new Candidate(station, asset, demand, remaining, units, units == 0 && reason == null ? "invalid" : reason);
    }

    private static Station station(ServerLevel level, String point) {
        var definition = TradePointDefinitionResolver.resolveBound(level, point).orElse(null);
        if (definition == null || definition.supplyTable() == null) return null;
        var data = TradePointEconomySavedData.get(level);
        var state = data.getOrCreate(point, level.getGameTime(), definition);
        if (data.currentState(point) == null) return null;
        return new Station(definition, state, demands(definition, state));
    }

    private static CargoTransferBackend.Outcome outcome(boolean success, String key) {
        return new CargoTransferBackend.Outcome(success, Component.translatable(LANG + key));
    }

    private record Station(TradePointDefinition definition, TradePointState state, List<Demand> demands) {}
    private record Candidate(Station station, CargoContainerInstance asset, Demand demand, int remaining, int units, String reason) {
        double reputationGain() {
            return demand == null || station.definition().manufacturer() == null ? 0 : demand.reputation() * units / demand.target();
        }
    }
}
