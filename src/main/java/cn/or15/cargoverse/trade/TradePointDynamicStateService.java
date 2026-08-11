package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Owns definition-derived, rebuildable trade-point state. */
public final class TradePointDynamicStateService {
    private static final List<String> SALE_LEVEL_ORDER = List.of("S", "M", "L", "X", "XL", "SP");

    private TradePointDynamicStateService() {}

    public static List<TradePointSaleSlot> saleSlots(ServerLevel level, String tradePointId) {
        return get(level, tradePointId).saleSlots();
    }

    public static int maximumListCount(ServerLevel level, String tradePointId) {
        return get(level, tradePointId).maximumListCount();
    }

    static TradePointDynamicState get(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return new TradePointDynamicState(tradePointId, 0, 0, 1.0D, List.of());
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        TradePointState active = TradePointDayProcessor.recoveredState(level, tradePointId);
        int signature = definitionSignature(definition);
        TradePointDynamicState current = data.dynamicState(tradePointId);
        if (current == null || current.definitionSignature() != signature) {
            reconcileInventoryTypes(data, active, definition);
            current = rebuild(tradePointId, definition, signature, active.activity());
            data.putDynamicState(current);
        } else {
            double multiplier = outputMultiplier(definition, active.activity());
            if (Double.compare(multiplier, current.outputMultiplier()) != 0) {
                current = new TradePointDynamicState(current.tradePointId(),
                    current.definitionSignature(), current.maximumListCount(), multiplier, current.saleSlots());
                data.putDynamicState(current);
            }
        }
        return current;
    }

    private static int definitionSignature(TradePointDefinition definition) {
        int hash = definition.id().hashCode();
        hash = 31 * hash + definition.saleCargo().hashCode();
        hash = 31 * hash + definition.outputResources().hashCode();
        hash = 31 * hash + definition.consumedResources().hashCode();
        hash = 31 * hash + definition.maximumListCount();
        hash = 31 * hash + Double.hashCode(definition.restockQuantityMin());
        hash = 31 * hash + Double.hashCode(definition.restockQuantityMax());
        for (CargoSaleDefinition.CargoEntry entry : definition.saleCargo()) {
            CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
            hash = 31 * hash + (cargo == null ? 0 : cargo.hashCode());
        }
        return hash;
    }

    private static void reconcileInventoryTypes(TradePointEconomySavedData data,
                                                TradePointState state,
                                                TradePointDefinition definition) {
        Map<String, Double> inputs = new LinkedHashMap<>();
        definition.consumedResources().forEach((type, resource) -> {
            if (!resource.inventory().enabled()) return;
            double value = state.inputsCargoUnits().getOrDefault(type, (double) resource.inventory().initial());
            inputs.put(type, Math.min(resource.inventory().max(), Math.max(0.0D, value)));
        });
        Map<String, Double> outputs = new LinkedHashMap<>();
        definition.outputResources().forEach((type, resource) -> outputs.put(type,
            Math.min(resource.stockMax(), Math.max(0.0D, state.outputCargoUnits().getOrDefault(type, 0.0D)))));
        if (!inputs.equals(state.inputsCargoUnits()) || !outputs.equals(state.outputCargoUnits()))
            data.put(TradePointInventoryService.copyStateWithInventories(state, inputs, outputs));
    }

    private static TradePointDynamicState rebuild(String id,
        TradePointDefinition definition, int signature, double activity) {
        int target = definition.maximumListCount();
        List<TradePointSaleSlot> slots = new ArrayList<>();
        Set<String> exact = new HashSet<>();
        Set<String> levelTypes = new HashSet<>();
        Random random = new Random(31L * id.hashCode() + signature);
        definition.saleCargo().stream().filter(CargoSaleDefinition.CargoEntry::alwaysAvailable)
            .forEach(entry -> addAnySupportedSlot(entry, definition, slots, exact, random));
        for (String levelName : SALE_LEVEL_ORDER) {
            for (Map.Entry<String, TradePointDefinition.ResourceDefinition> output : definition.outputResources().entrySet()) {
                if (slots.stream().filter(slot -> !slot.alwaysAvailable()).count() >= target) break;
                String levelType = levelName + "|" + output.getKey();
                if (levelTypes.contains(levelType)) continue;
                List<CargoSaleDefinition.CargoEntry> candidates = definition.saleCargo().stream()
                    .filter(entry -> !entry.alwaysAvailable())
                    .filter(entry -> {
                        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
                        return cargo != null && levelName.equals(cargo.cargoLevel()) && cargo.cargoTypes().containsKey(output.getKey());
                    }).filter(entry -> !exact.contains(entry.cargoDefinitionId() + "|" + output.getKey())).toList();
                if (candidates.isEmpty()) continue;
                CargoSaleDefinition.CargoEntry picked = weightedPick(candidates, random);
                slots.add(new TradePointSaleSlot(picked.cargoDefinitionId(), output.getKey(),
                    Math.max(picked.requiredProsperity(), output.getValue().requiredProsperity()), false));
                exact.add(picked.cargoDefinitionId() + "|" + output.getKey());
                levelTypes.add(levelType);
            }
        }
        return new TradePointDynamicState(id, signature, target,
            outputMultiplier(definition, activity), slots);
    }

    private static double outputMultiplier(TradePointDefinition definition, double activity) {
        return definition.restockQuantityMin() + (definition.restockQuantityMax() - definition.restockQuantityMin())
            * Math.max(0.0D, Math.min(1.0D, activity));
    }

    private static void addAnySupportedSlot(CargoSaleDefinition.CargoEntry entry, TradePointDefinition definition,
                                             List<TradePointSaleSlot> slots, Set<String> exact, Random random) {
        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
        if (cargo == null) return;
        List<String> types = cargo.cargoTypes().keySet().stream().filter(definition.outputResources()::containsKey).toList();
        if (types.isEmpty()) return;
        int roll = random.nextInt(Math.max(1, types.stream().mapToInt(type -> Math.max(0, cargo.cargoTypes().get(type).weight())).sum()));
        String type = types.get(types.size() - 1);
        for (String candidate : types) {
            roll -= Math.max(0, cargo.cargoTypes().get(candidate).weight());
            if (roll < 0) { type = candidate; break; }
        }
        if (!exact.add(entry.cargoDefinitionId() + "|" + type)) return;
        slots.add(new TradePointSaleSlot(entry.cargoDefinitionId(), type,
            Math.max(entry.requiredProsperity(), definition.outputResource(type).requiredProsperity()), true));
    }

    private static CargoSaleDefinition.CargoEntry weightedPick(List<CargoSaleDefinition.CargoEntry> entries, Random random) {
        long roll = random.nextLong(Math.max(1L, entries.stream().mapToLong(CargoSaleDefinition.CargoEntry::weight).sum()));
        for (CargoSaleDefinition.CargoEntry entry : entries) {
            roll -= entry.weight();
            if (roll < 0L) return entry;
        }
        return entries.get(entries.size() - 1);
    }
}
