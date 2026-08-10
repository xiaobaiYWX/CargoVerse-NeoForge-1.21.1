package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoType;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Immutable facts captured when a cargo instance is created.
 * Existing cargo must not change when datapacks are reloaded or its physics structure is unloaded.
 */
public record CargoInstanceSnapshot(
    int dataVersion,
    String displayName,
    String cargoDescription,
    String templateId,
    String cargoType,
    String cargoLevel,
    int cargoUnits,
    int baseBuyPrice,
    int baseSellPrice,
    int licenseExperience,
    int tradePointExperience,
    String currencyId,
    int maxOwned,
    double maxIntegrity,
    double mass,
    String affixIdsRaw,
    String affixDefinitionsJson,
    String purchaseCurrencyId,
    int purchasePrice
) {
    public static final int CURRENT_VERSION = 2;
    private static final Gson GSON = new Gson();
    public static final CargoInstanceSnapshot EMPTY = new CargoInstanceSnapshot(
        CURRENT_VERSION,
        "", "", "", CargoType.NONE.id(), CargoLevel.DEFAULT, 0,
        0, 0, 0, 0, "", 1, 0.0D, 0.0D, "", "[]", "", 0
    );

    public CargoInstanceSnapshot {
        dataVersion = Math.max(0, dataVersion);
        displayName = safe(displayName);
        cargoDescription = cargoDescription == null ? "" : cargoDescription;
        templateId = safe(templateId);
        cargoType = CargoType.normalize(cargoType);
        cargoLevel = CargoLevel.normalize(cargoLevel);
        cargoUnits = Math.max(0, cargoUnits);
        baseBuyPrice = Math.max(0, baseBuyPrice);
        baseSellPrice = Math.max(0, baseSellPrice);
        licenseExperience = Math.max(0, licenseExperience);
        tradePointExperience = Math.max(0, tradePointExperience);
        currencyId = safe(currencyId);
        maxOwned = Math.max(1, maxOwned);
        maxIntegrity = Double.isFinite(maxIntegrity) ? Math.max(0.0D, maxIntegrity) : 0.0D;
        mass = Double.isFinite(mass) ? Math.max(0.0D, mass) : 0.0D;
        affixIdsRaw = safe(affixIdsRaw);
        affixDefinitionsJson = safe(affixDefinitionsJson);
        purchaseCurrencyId = safe(purchaseCurrencyId);
        purchasePrice = Math.max(0, purchasePrice);
    }

    public static CargoInstanceSnapshot capture(CargoDefinition definition,
                                                String cargoType,
                                                double mass,
                                                String purchaseCurrencyId,
                                                int purchasePrice) {
        if (definition == null) return EMPTY;
        CargoDefinition.CargoTypeVariant variant = definition.variant(cargoType);
        String affixes = CargoAffixHelper.serializeAffixIds(variant.affixes());
        return new CargoInstanceSnapshot(
            CURRENT_VERSION,
            definition.displayName(),
            definition.cargoDescription(),
            definition.template() == null ? "" : definition.template().toString(),
            cargoType,
            definition.cargoLevel(),
            variant.cargoUnits(),
            variant.baseBuyPrice(),
            variant.baseSellPrice(),
            variant.licenseExperience(),
            variant.tradePointExperience(),
            definition.currencyId(),
            definition.maxOwned(),
            variant.affixes().isEmpty() ? 0.0D : definition.maxIntegrity(),
            mass,
            affixes,
            captureAffixes(definition, cargoType, variant.affixes()),
            purchaseCurrencyId,
            purchasePrice
        );
    }

    public boolean isEmpty() {
        return displayName.isBlank() && currencyId.isBlank() && mass <= 0.0D
            && baseBuyPrice <= 0 && baseSellPrice <= 0;
    }

    public boolean requiresMigration() {
        return dataVersion < CURRENT_VERSION || isEmpty();
    }

    public CargoAffixDefinition affixDefinition(String affixId) {
        String wanted = safe(affixId);
        if (wanted.isBlank() || affixDefinitionsJson.isBlank()) return null;
        try {
            JsonArray array = GSON.fromJson(affixDefinitionsJson, JsonArray.class);
            if (array == null) return null;
            for (JsonElement element : array) {
                if (element == null || !element.isJsonObject()) continue;
                JsonObject json = element.getAsJsonObject();
                String key = string(json, "key");
                String storedId = string(json, "id");
                ResourceLocation parsedStoredId = ResourceLocation.tryParse(storedId);
                if (!wanted.equals(key)
                    && !wanted.equals(storedId)
                    && (parsedStoredId == null || !wanted.equals(parsedStoredId.getPath()))) continue;
                ResourceLocation id = parsedStoredId;
                if (id == null) return null;
                JsonObject params = json.has("params") && json.get("params").isJsonObject()
                    ? json.getAsJsonObject("params").deepCopy()
                    : new JsonObject();
                return new CargoAffixDefinition(
                    id,
                    string(json, "name"),
                    string(json, "description"),
                    string(json, "type"),
                    params
                );
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", dataVersion);
        tag.putString("DisplayName", displayName);
        tag.putString("CargoDescription", cargoDescription);
        tag.putString("TemplateId", templateId);
        tag.putString("CargoType", cargoType);
        tag.putString("CargoLevel", cargoLevel);
        tag.putInt("CargoUnits", cargoUnits);
        tag.putInt("BaseBuyPrice", baseBuyPrice);
        tag.putInt("BaseSellPrice", baseSellPrice);
        tag.putInt("LicenseExperience", licenseExperience);
        tag.putInt("TradePointExperience", tradePointExperience);
        tag.putString("CurrencyId", currencyId);
        tag.putInt("MaxOwned", maxOwned);
        tag.putDouble("MaxIntegrity", maxIntegrity);
        tag.putDouble("Mass", mass);
        tag.putString("AffixIdsRaw", affixIdsRaw);
        tag.putString("AffixDefinitionsJson", affixDefinitionsJson);
        tag.putString("PurchaseCurrencyId", purchaseCurrencyId);
        tag.putInt("PurchasePrice", purchasePrice);
        return tag;
    }

    public static CargoInstanceSnapshot fromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        return new CargoInstanceSnapshot(
            tag.contains("DataVersion") ? tag.getInt("DataVersion") : 0,
            tag.getString("DisplayName"),
            tag.getString("CargoDescription"),
            tag.getString("TemplateId"),
            tag.getString("CargoType"),
            tag.getString("CargoLevel"),
            tag.getInt("CargoUnits"),
            tag.getInt("BaseBuyPrice"),
            tag.getInt("BaseSellPrice"),
            tag.getInt("LicenseExperience"),
            tag.getInt("TradePointExperience"),
            tag.getString("CurrencyId"),
            tag.getInt("MaxOwned"),
            tag.getDouble("MaxIntegrity"),
            tag.getDouble("Mass"),
            tag.getString("AffixIdsRaw"),
            tag.getString("AffixDefinitionsJson"),
            tag.getString("PurchaseCurrencyId"),
            tag.getInt("PurchasePrice")
        );
    }

    private static String captureAffixes(CargoDefinition definition, String cargoType, List<String> affixIds) {
        JsonArray array = new JsonArray();
        for (String key : affixIds) {
            CargoAffixDefinition affix = definition.inlineAffix(cargoType, key);
            if (affix == null) continue;
            JsonObject json = new JsonObject();
            json.addProperty("key", key);
            json.addProperty("id", affix.id().toString());
            json.addProperty("name", affix.name());
            json.addProperty("description", affix.description());
            json.addProperty("type", affix.type());
            json.add("params", affix.params() == null ? new JsonObject() : affix.params().deepCopy());
            array.add(json);
        }
        return GSON.toJson(array);
    }

    private static String string(JsonObject json, String key) {
        return json != null && json.has(key) && json.get(key).isJsonPrimitive()
            ? json.get(key).getAsString()
            : "";
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
