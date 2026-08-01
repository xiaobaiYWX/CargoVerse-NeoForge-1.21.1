package cn.or15.vstrade.cargo;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.currency.CurrencyService;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class CargoDefinitionSelection {
    private CargoDefinitionSelection() {
    }

    public static List<String> parseCargoDefinitionIds(String raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String token : tokenize(raw)) {
            ResourceLocation id = ResourceLocation.tryParse(token);
            if (id != null && CargoDefinitionReloadListener.INSTANCE.has(id.toString())) {
                out.add(id.toString());
            }
        }
        return new ArrayList<>(out);
    }

    public static String serializeCargoDefinitionIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        List<String> out = new ArrayList<>();
        for (String value : ids) {
            ResourceLocation id = ResourceLocation.tryParse(value);
            if (id != null) {
                out.add(id.toString());
            }
        }
        return String.join(", ", out);
    }

    public static Map<String, Integer> parseCargoDefinitionWeights(String raw) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String token : raw.split("[,\\n\\r]+")) {
            String[] parts = token.trim().split("=", 2);
            if (parts.length != 2 || ResourceLocation.tryParse(parts[0].trim()) == null) {
                continue;
            }
            try {
                out.put(parts[0].trim(), Math.max(1, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String serializeCargoDefinitionWeights(Map<String, Integer> weights) {
        if (weights == null || weights.isEmpty()) {
            return "";
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            if (ResourceLocation.tryParse(entry.getKey()) != null) {
                out.add(entry.getKey() + "=" + Math.max(1, entry.getValue() == null ? 1 : entry.getValue()));
            }
        }
        return String.join(", ", out);
    }

    public static List<String> findPurchasableCargoDefinitionIds(ServerLevel level, BlockPos pos, CargoSpawnerBlockEntity spawner) {
        return level == null || pos == null || spawner == null ? List.of() : parseCargoDefinitionIds(spawner.getCargoDefinitionIdsRaw());
    }

    public static List<String> pickDailyDisplayedCargoDefinitionIds(CargoSpawnerBlockEntity spawner, List<String> source, long dayIndex) {
        if (spawner == null || source == null || source.isEmpty()) {
            return List.of();
        }
        int count = Math.max(1, spawner.getDisplayCount());
        if (source.size() <= count) {
            return List.copyOf(source);
        }
        Map<String, Integer> weights = parseCargoDefinitionWeights(spawner.getWeightsRaw());
        Random random = new Random(spawner.getBlockPos().asLong() ^ dayIndex * 1103515245L ^ 0x9E3779B97F4A7C15L);
        List<String> pool = new ArrayList<>(source);
        List<String> picked = new ArrayList<>(count);
        while (!pool.isEmpty() && picked.size() < count) {
            int totalWeight = pool.stream().mapToInt(id -> Math.max(1, weights.getOrDefault(id, 1))).sum();
            int roll = random.nextInt(Math.max(1, totalWeight));
            int selected = pool.size() - 1;
            for (int i = 0, cursor = 0; i < pool.size(); i++) {
                cursor += Math.max(1, weights.getOrDefault(pool.get(i), 1));
                if (roll < cursor) {
                    selected = i;
                    break;
                }
            }
            picked.add(pool.remove(selected));
        }
        return picked;
    }

    public static Map<String, CargoPricePreview> buildCargoDefinitionPricePreviews(ServerLevel level, CargoSpawnerBlockEntity spawner, String rawIds) {
        Map<String, CargoPricePreview> out = new LinkedHashMap<>();
        if (level == null || spawner == null) {
            return out;
        }
        for (String id : parseCargoDefinitionIds(rawIds)) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(id);
            if (definition != null) {
                out.put(id, pricePreview(level, spawner, id, definition));
            }
        }
        return out;
    }

    public static Map<String, CargoPricePreview> buildSaleSlotPricePreviews(ServerLevel level, CargoSpawnerBlockEntity spawner, List<String> saleSlotKeys) {
        Map<String, CargoPricePreview> out = new LinkedHashMap<>();
        if (level == null || spawner == null || saleSlotKeys == null) return out;
        for (String slotKey : saleSlotKeys) {
            String definitionId = spawner.displayedCargoDefinitionId(slotKey);
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(definitionId);
            if (definition != null) out.put(slotKey, pricePreview(level, spawner, slotKey, definition));
        }
        return out;
    }

    public static Map<String, CargoStructurePreviewSnapshot> buildCargoDefinitionStructurePreviews(ServerLevel level, List<String> ids, Map<String, String> cargoTypes) {
        Map<String, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        if (level == null || ids == null) {
            return out;
        }
        for (String id : ids) {
            String definitionId = CargoSpawnerBlockEntity.definitionIdFromSaleSlot(id);
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(definitionId);
            if (definition != null) {
                out.put(id, CargoStructurePreviewSnapshot.read(level, definition, cargoTypes == null ? definition.cargoType() : cargoTypes.getOrDefault(id, definition.cargoType())));
            }
        }
        return out;
    }

    public static Map<String, CargoStructurePreviewSnapshot> buildCargoDefinitionStructurePreviews(ServerLevel level, List<String> ids) {
        return buildCargoDefinitionStructurePreviews(level, ids, Map.of());
    }

    private static CargoPricePreview pricePreview(ServerLevel level, CargoSpawnerBlockEntity spawner, String id, CargoDefinition definition) {
        String tradePointId = safe(spawner.getTradePointId());
        if (tradePointId.isBlank()) {
            return CargoPricePreview.EMPTY;
        }
        String cargoType = spawner.displayedCargoType(id);
        int baseBuyPrice = definition.variant(cargoType).baseBuyPrice();
        int current = Math.max(0, (int) Math.round(baseBuyPrice * TradePointEconomyHelper.currentBuyModifier(level, tradePointId, id, cargoType)));
        int delta = baseBuyPrice <= 0 ? 0 : TradePointEconomyHelper.deltaPercent(current, baseBuyPrice);
        return new CargoPricePreview(CurrencyService.displayName(definition.currencyId()), current, baseBuyPrice, delta, 1.0D, true, "");
    }

    private static List<String> tokenize(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String token : raw.split("[,\\s]+")) {
            if (!token.isBlank()) {
                out.add(token.trim());
            }
        }
        return out;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
