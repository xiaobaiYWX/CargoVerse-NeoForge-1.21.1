package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoGood;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;


/** Flattened, non-persisted network projection used by legacy-shaped screens and task previews. */
public record CargoDisplaySnapshot(
    int viewVersion,
    String displayName,
    String cargoDescription,
    String templateId,
    String cargoGood,
    String cargoLevel,
    int cargoUnits,
    int baseBuyPrice,
    int baseSellPrice,
    int licenseExperience,
    int tradePointExperience,
    String currencyId,
    int dispatchPoints,
    double maxIntegrity,
    double mass,
    String affixIdsRaw,
    String affixDefinitionsJson,
    String purchaseCurrencyId,
    int purchasePrice
) {
    public static final int CURRENT_VERSION = 2;
    private static final Gson GSON = new Gson();
    public static final CargoDisplaySnapshot EMPTY = new CargoDisplaySnapshot(
        CURRENT_VERSION, "", "", "", CargoGood.NONE.id(), CargoLevel.DEFAULT, 0,
        0, 0, 0, 0, "", 1, 0.0D, 0.0D, "", "[]", "", 0);

    public CargoDisplaySnapshot {
        viewVersion = CURRENT_VERSION;
        displayName = safe(displayName);
        cargoDescription = cargoDescription == null ? "" : cargoDescription;
        templateId = safe(templateId);
        cargoGood = CargoGood.normalize(cargoGood);
        cargoLevel = safe(cargoLevel).isBlank() ? CargoLevel.DEFAULT : safe(cargoLevel);
        cargoUnits = Math.max(0, cargoUnits);
        baseBuyPrice = Math.max(0, baseBuyPrice);
        baseSellPrice = Math.max(0, baseSellPrice);
        licenseExperience = Math.max(0, licenseExperience);
        tradePointExperience = Math.max(0, tradePointExperience);
        currencyId = safe(currencyId);
        dispatchPoints = Math.max(0, dispatchPoints);
        maxIntegrity = finite(maxIntegrity);
        mass = finite(mass);
        affixIdsRaw = safe(affixIdsRaw);
        affixDefinitionsJson = safe(affixDefinitionsJson);
        purchaseCurrencyId = safe(purchaseCurrencyId);
        purchasePrice = Math.max(0, purchasePrice);
    }

    public static CargoDisplaySnapshot fromAsset(CargoContainerInstance asset) {
        if (asset == null) return EMPTY;
        CargoLoad load = asset.load();
        return new CargoDisplaySnapshot(CURRENT_VERSION, asset.container().displayName(),
            asset.container().description(), asset.container().templateId(),
            asset.hasCargo() ? load.cargoGood() : CargoGood.NONE.id(), asset.container().sizeClass(),
            asset.hasCargo() ? load.units() : 0, load.baseBuyPrice(), load.baseSellPrice(),
            load.licenseExperience(), load.tradePointExperience(), load.currencyId(), CargoContainerDispatchPoints.pointsFor(asset),
            load.maxIntegrity(), asset.totalMass(), load.affixIdsRaw(), load.affixDefinitionsJson(),
            asset.hasCargo() ? load.settlementCurrencyId() : asset.container().purchaseCurrencyId(),
            asset.container().purchasePrice() + (asset.hasCargo() ? load.acquisitionCost() : 0));
    }

    public boolean isEmpty() { return CargoGood.NONE.id().equals(cargoGood) || cargoUnits <= 0; }
    public CargoAffixDefinition affixDefinition(String affixId) {
        return CargoAffixSerialization.find(affixDefinitionsJson, affixId);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("ViewVersion", CURRENT_VERSION);
        tag.putString("DisplayName", displayName);
        tag.putString("CargoDescription", cargoDescription);
        tag.putString("TemplateId", templateId);
        tag.putString("CargoGood", cargoGood);
        tag.putString("CargoLevel", cargoLevel);
        tag.putInt("CargoUnits", cargoUnits);
        tag.putInt("BaseBuyPrice", baseBuyPrice);
        tag.putInt("BaseSellPrice", baseSellPrice);
        tag.putInt("LicenseExperience", licenseExperience);
        tag.putInt("TradePointExperience", tradePointExperience);
        tag.putString("CurrencyId", currencyId);
        tag.putInt("DispatchPoints", dispatchPoints);
        tag.putDouble("MaxIntegrity", maxIntegrity);
        tag.putDouble("Mass", mass);
        tag.putString("AffixIdsRaw", affixIdsRaw);
        tag.putString("AffixDefinitionsJson", affixDefinitionsJson);
        tag.putString("PurchaseCurrencyId", purchaseCurrencyId);
        tag.putInt("PurchasePrice", purchasePrice);
        return tag;
    }

    public static CargoDisplaySnapshot fromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty() || tag.getInt("ViewVersion") != CURRENT_VERSION) return EMPTY;
        return new CargoDisplaySnapshot(CURRENT_VERSION, tag.getString("DisplayName"),
            tag.getString("CargoDescription"), tag.getString("TemplateId"), tag.getString("CargoGood"),
            tag.getString("CargoLevel"), tag.getInt("CargoUnits"), tag.getInt("BaseBuyPrice"),
            tag.getInt("BaseSellPrice"), tag.getInt("LicenseExperience"), tag.getInt("TradePointExperience"),
            tag.getString("CurrencyId"), readDispatchPoints(tag), tag.getDouble("MaxIntegrity"),
            tag.getDouble("Mass"), tag.getString("AffixIdsRaw"), tag.getString("AffixDefinitionsJson"),
            tag.getString("PurchaseCurrencyId"), tag.getInt("PurchasePrice"));
    }

    private static double finite(double value) { return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D; }
    private static String safe(String value) { return value == null ? "" : value.trim(); }
    private static int readDispatchPoints(CompoundTag tag) {
        if (tag.contains("DispatchPoints")) return Math.max(1, tag.getInt("DispatchPoints"));
        return switch (tag.getString("CargoLevel").toUpperCase(java.util.Locale.ROOT)) {
            case "M" -> 2;
            case "L" -> 4;
            case "X" -> 6;
            case "XL" -> 8;
            default -> 1;
        };
    }
}
