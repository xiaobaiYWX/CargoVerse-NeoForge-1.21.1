package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.trade.CargoIntegrityReward;
import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Read-only presentation projection built directly from the authoritative container instance. */
public record CargoDisplayInfo(
    long cargoBoxId,
    String cargoDefinitionId,
    String title,
    String cargoGood,
    String cargoLevel,
    int cargoUnits,
    List<String> affixIds,
    List<String> affixNameKeys,
    int baseBuyPrice,
    int baseSellPrice,
    int licenseExperience,
    String currencyId,
    int dispatchPoints,
    double integrity,
    double maxIntegrity,
    double integrityRatio,
    String status,
    String invalidReason,
    String purchaseCurrencyId,
    int purchasePrice,
    double mass,
    long spawnGameTime,
    String ownerId
) {
    public static CargoDisplayInfo fromInstance(CargoContainerInstance asset) {
        if (asset == null) return empty();
        CargoLoad load = asset.load();
        List<String> affixes = asset.hasCargo() ? CargoAffixHelper.parseAffixIds(load.affixIdsRaw()) : List.of();
        double maxIntegrity = affixes.isEmpty() ? 0.0D : load.maxIntegrity();
        double integrity = affixes.isEmpty() ? 0.0D : load.integrity();
        String status = asset.hasCargo() ? load.status() : asset.status();
        String reason = asset.hasCargo() ? load.invalidReason() : asset.invalidReason();
        return new CargoDisplayInfo(
            asset.containerId(), asset.containerDefinitionId(),
            firstNonBlank(asset.container().displayName(), asset.containerDefinitionId()),
            asset.hasCargo() ? load.cargoGood() : CargoGood.NONE.id(), asset.container().sizeClass(),
            asset.hasCargo() ? load.units() : 0, affixes, affixNameKeys(load.good(), affixes),
            load.baseBuyPrice(), load.baseSellPrice(), load.licenseExperience(), load.currencyId(),
            CargoContainerDispatchPoints.pointsFor(asset), integrity, maxIntegrity,
            affixes.isEmpty() ? -1.0D : load.integrityRatio(), firstNonBlank(status, "active"), safe(reason),
            asset.hasCargo() ? load.settlementCurrencyId() : asset.container().purchaseCurrencyId(),
            asset.container().purchasePrice() + (asset.hasCargo() ? load.acquisitionCost() : 0),
            asset.totalMass(), asset.createdGameTime(), asset.ownerId().toString());
    }

    public static CargoDisplayInfo fromSnapshot(long containerId, String definitionId,
                                                CargoDisplaySnapshot snapshot, String status,
                                                double integrity, double maxIntegrity,
                                                double integrityRatio, long createdGameTime) {
        CargoDisplaySnapshot view = snapshot == null ? CargoDisplaySnapshot.EMPTY : snapshot;
        List<String> affixes = CargoAffixHelper.parseAffixIds(view.affixIdsRaw());
        CargoGoodSnapshot good = new CargoGoodSnapshot(
            view.cargoGood(), view.displayName(), 0.0D, 0, 0.0D, 0.0D,
            view.maxIntegrity(), view.affixIdsRaw(), view.affixDefinitionsJson());
        return new CargoDisplayInfo(containerId, safe(definitionId),
            firstNonBlank(view.displayName(), definitionId), view.cargoGood(), view.cargoLevel(),
            view.cargoUnits(), affixes, affixNameKeys(good, affixes), view.baseBuyPrice(),
            view.baseSellPrice(), view.licenseExperience(), view.currencyId(), view.dispatchPoints(),
            affixes.isEmpty() ? 0.0D : integrity, affixes.isEmpty() ? 0.0D : maxIntegrity,
            affixes.isEmpty() ? -1.0D : integrityRatio, firstNonBlank(status, "active"), "",
            view.purchaseCurrencyId(), view.purchasePrice(), view.mass(), createdGameTime, "");
    }

    public static CargoDisplayInfo empty() {
        return new CargoDisplayInfo(-1L, "", "", CargoGood.NONE.id(), CargoLevel.DEFAULT, 0, List.of(),
            List.of(), 0, 0, 0, "", 1, 0.0D, 0.0D, -1.0D, "active", "", "", 0, 0.0D, 0L, "");
    }

    public String purchasePriceText() {
        return purchaseCurrencyId.isBlank() && purchasePrice <= 0 ? "-" : priceText(purchaseCurrencyId, purchasePrice);
    }
    public String definitionCurrencyText() { return currencyId.isBlank() ? "-" : currencyName(currencyId); }
    public String integrityText() {
        return !hasIntegrity() ? "-" : String.format(java.util.Locale.ROOT, "%.0f%% (%.0f / %.0f)",
            integrityRatio * 100.0D, integrity, maxIntegrity);
    }
    public boolean hasIntegrity() { return maxIntegrity > 0.0D && integrityRatio >= 0.0D; }

    public long remainingTimeTicks(ServerLevel level, CargoContainerInstance asset) {
        long deadline = timeLimitDeadline(asset);
        return deadline <= 0L || level == null ? -1L : Math.max(0L, deadline - level.getGameTime());
    }

    public String statusArg() {
        if (!"invalid".equalsIgnoreCase(status)) return CargoInfoTextArg.key("item.cargoverse.cargo_info.status.active");
        String reasonKey = invalidReasonKey(invalidReason);
        if (reasonKey != null) return CargoInfoTextArg.key(reasonKey);
        return invalidReason.isBlank() ? CargoInfoTextArg.key("item.cargoverse.cargo_info.status.invalid") : invalidReason;
    }

    public int expectedLicenseExperience() {
        return "invalid".equalsIgnoreCase(status) ? 0 : CargoIntegrityReward.apply(licenseExperience, integrityRatio);
    }

    public static String priceText(String itemId, int count) {
        return safe(itemId).isBlank() || count <= 0
            ? CargoInfoTextArg.key("item.cargoverse.cargo_info.price.free") : currencyName(itemId) + " x" + count;
    }

    public static String currencyName(String currencyId) {
        String resolved = CurrencyService.displayName(currencyId);
        if (!safe(resolved).equals(safe(currencyId))) return resolved;
        ResourceLocation id = ResourceLocation.tryParse(safe(currencyId));
        if (id == null) return safe(currencyId).isBlank() ? "-" : safe(currencyId);
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == Items.AIR ? currencyId : item.getDescription().getString();
    }

    public static String invalidReasonKey(String reason) {
        return switch (reason == null ? "" : reason) {
            case "time_limit" -> "item.cargoverse.cargo_info.invalid_reason.time_limit";
            case "water_damage" -> "item.cargoverse.cargo_info.invalid_reason.water_damage";
            case "rain_damage" -> "item.cargoverse.cargo_info.invalid_reason.rain_damage";
            case "cold_damage" -> "item.cargoverse.cargo_info.invalid_reason.cold_damage";
            case "tipped_damage" -> "item.cargoverse.cargo_info.invalid_reason.tipped_damage";
            case "impact_damage" -> "item.cargoverse.cargo_info.invalid_reason.impact_damage";
            case "cold_chain_damage" -> "item.cargoverse.cargo_info.invalid_reason.cold_chain_damage";
            case "height_limit_damage" -> "item.cargoverse.cargo_info.invalid_reason.height_limit_damage";
            case "light_damage" -> "item.cargoverse.cargo_info.invalid_reason.light_damage";
            case "fire_damage" -> "item.cargoverse.cargo_info.invalid_reason.fire_damage";
            default -> null;
        };
    }

    private static List<String> affixNameKeys(CargoGoodSnapshot good, List<String> affixIds) {
        if (good == null || affixIds.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String id : affixIds) out.add(affixNameKey(good.affixDefinition(id), id));
        return List.copyOf(out);
    }

    private static String affixNameKey(CargoAffixDefinition affix, String id) {
        if (affix == null || affix.type() == null) return safe(id);
        return switch (affix.type()) {
            case "time_limit" -> "affix.cargoverse.time_limit.name";
            case "moisture_proof" -> "affix.cargoverse.moisture_proof.name";
            case "cold_proof" -> "affix.cargoverse.cold_proof.name";
            case "keep_upright" -> "affix.cargoverse.keep_upright.name";
            case "fragile" -> "affix.cargoverse.fragile.name";
            case "cold_chain" -> "affix.cargoverse.cold_chain.name";
            case "height_limit" -> "affix.cargoverse.height_limit.name";
            case "light_sensitive" -> "affix.cargoverse.light_sensitive.name";
            case "radioactive" -> "affix.cargoverse.radioactive.name";
            case "flammable" -> "affix.cargoverse.flammable.name";
            default -> safe(id);
        };
    }

    private static long timeLimitDeadline(CargoContainerInstance asset) {
        if (asset == null || !asset.hasCargo()) return 0L;
        CargoAffixDefinition definition = asset.load().good().affixDefinition("time_limit");
        if (definition == null) return 0L;
        CompoundTag state = asset.load().affixState().getCompound("cargoverse:time_limit");
        if (state.contains("deadlineGameTime", Tag.TAG_LONG)) return state.getLong("deadlineGameTime");
        return asset.load().loadedGameTime() + Math.max(20, definition.paramAsInt("time_limit_ticks", 24000));
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) if (!safe(value).isBlank()) return safe(value);
        return "";
    }
    private static String safe(String value) { return value == null ? "" : value.trim(); }

    public static final class CargoInfoTextArg {
        private static final String PREFIX = "@@";
        private CargoInfoTextArg() {}
        public static String key(String key) { return PREFIX + key; }
    }
}
