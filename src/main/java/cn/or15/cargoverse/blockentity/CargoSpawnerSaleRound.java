package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.trade.TradePointSaleSlot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Visible sale slots shared by every terminal bound to a trade point. */
final class CargoSpawnerSaleRound {
    private static final String SEPARATOR = "|";
    private final List<String> keys = new ArrayList<>();
    private final Map<String, String> cargoTypes = new LinkedHashMap<>();

    boolean synchronize(List<TradePointSaleSlot> slots) {
        List<String> nextKeys = slots.stream().map(slot -> key(slot.cargoDefinitionId(), slot.cargoType())).toList();
        Map<String, String> nextTypes = new LinkedHashMap<>();
        slots.forEach(slot -> nextTypes.put(key(slot.cargoDefinitionId(), slot.cargoType()), slot.cargoType()));
        if (this.keys.equals(nextKeys) && this.cargoTypes.equals(nextTypes)) return false;
        this.keys.clear();
        this.keys.addAll(nextKeys);
        this.cargoTypes.clear();
        this.cargoTypes.putAll(nextTypes);
        return true;
    }

    boolean clear() {
        if (this.keys.isEmpty() && this.cargoTypes.isEmpty()) return false;
        this.keys.clear();
        this.cargoTypes.clear();
        return true;
    }

    boolean contains(String saleSlotKey) { return this.keys.contains(normalize(saleSlotKey, 320)); }
    List<String> keys() { return List.copyOf(this.keys); }
    Map<String, String> cargoTypes() { return Map.copyOf(this.cargoTypes); }
    String cargoType(String saleSlotKey) {
        String normalized = normalize(saleSlotKey, 320);
        return this.cargoTypes.getOrDefault(normalized, cargoTypeFromKey(normalized));
    }

    static String key(String cargoDefinitionId, String cargoType) {
        String definitionId = normalize(cargoDefinitionId, 256);
        return definitionId.isBlank() ? "" : definitionId + SEPARATOR + CargoType.normalize(cargoType);
    }

    static String definitionIdFromKey(String saleSlotKey) {
        String key = normalize(saleSlotKey, 320);
        int separator = key.lastIndexOf(SEPARATOR);
        return separator < 0 ? key : normalize(key.substring(0, separator), 256);
    }

    static String cargoTypeFromKey(String saleSlotKey) {
        String key = normalize(saleSlotKey, 320);
        int separator = key.lastIndexOf(SEPARATOR);
        return separator < 0 ? CargoType.NONE.id() : CargoType.normalize(key.substring(separator + 1));
    }

    static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}
