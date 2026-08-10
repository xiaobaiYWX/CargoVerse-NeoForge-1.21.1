package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoIntegrityReward;
import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.currency.CurrencyService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public record CargoDisplayInfo(
    long cargoBoxId,
    String cargoDefinitionId,
    String title,
    String cargoType,
    String cargoLevel,
    int cargoUnits,
    List<String> affixIds,
    List<String> affixNameKeys,
    int baseBuyPrice,
    int baseSellPrice,
    int licenseExperience,
    String currencyId,
    int maxOwned,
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
    public static CargoDisplayInfo fromInstance(long cargoBoxId, CargoRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry != null && runtimeEntry.snapshot() != null) {
            CargoInstanceSnapshot snapshot = runtimeEntry.snapshot();
            List<String> snapshotAffixes = CargoAffixHelper.parseAffixIds(snapshot.affixIdsRaw());
            boolean hasIntegrity = !snapshotAffixes.isEmpty();
            double maxIntegrity = hasIntegrity ? runtimeEntry.maxIntegrity() : 0.0D;
            double integrity = hasIntegrity ? runtimeEntry.integrity() : 0.0D;
            double ratio = maxIntegrity <= 0.0D ? -1.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
            return new CargoDisplayInfo(
                cargoBoxId,
                runtimeEntry.cargoDefinitionId(),
                firstNonBlank(snapshot.displayName(), runtimeEntry.cargoDefinitionId()),
                snapshot.cargoType(),
                snapshot.cargoLevel(),
                snapshot.cargoUnits(),
                snapshotAffixes,
                snapshotAffixNameKeys(snapshot, snapshotAffixes),
                snapshot.baseBuyPrice(),
                snapshot.baseSellPrice(),
                snapshot.licenseExperience(),
                snapshot.currencyId(),
                snapshot.maxOwned(),
                integrity,
                maxIntegrity,
                ratio,
                firstNonBlank(runtimeEntry.status(), "active"),
                safe(runtimeEntry.invalidReason()),
                snapshot.purchaseCurrencyId(),
                snapshot.purchasePrice(),
                snapshot.mass(),
                runtimeEntry.spawnGameTime(),
                String.valueOf(runtimeEntry.ownerId())
            );
        }
        return empty();
    }

    public static CargoDisplayInfo empty() {
        return new CargoDisplayInfo(-1L, "", "", CargoType.NONE.id(), CargoLevel.DEFAULT, 0, List.of(), List.of(), 0, 0, 0, "", 1, 0.0D, 0.0D, -1.0D, "active", "", "", 0, 0.0D, 0L, "");
    }

    public static CargoDisplayInfo fromSnapshot(long cargoBoxId,
                                                String cargoDefinitionId,
                                                CargoInstanceSnapshot snapshot,
                                                String status,
                                                double integrity,
                                                double maxIntegrity,
                                                double integrityRatio,
                                                long spawnGameTime) {
        CargoInstanceSnapshot safeSnapshot = snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot;
        List<String> affixes = CargoAffixHelper.parseAffixIds(safeSnapshot.affixIdsRaw());
        return new CargoDisplayInfo(
            cargoBoxId,
            safe(cargoDefinitionId),
            firstNonBlank(safeSnapshot.displayName(), cargoDefinitionId),
            safeSnapshot.cargoType(),
            safeSnapshot.cargoLevel(),
            safeSnapshot.cargoUnits(),
            affixes,
            snapshotAffixNameKeys(safeSnapshot, affixes),
            safeSnapshot.baseBuyPrice(),
            safeSnapshot.baseSellPrice(),
            safeSnapshot.licenseExperience(),
            safeSnapshot.currencyId(),
            safeSnapshot.maxOwned(),
            affixes.isEmpty() ? 0.0D : integrity,
            affixes.isEmpty() ? 0.0D : maxIntegrity,
            affixes.isEmpty() ? -1.0D : integrityRatio,
            firstNonBlank(status, "active"),
            "",
            safeSnapshot.purchaseCurrencyId(),
            safeSnapshot.purchasePrice(),
            safeSnapshot.mass(),
            spawnGameTime,
            ""
        );
    }

    public CargoDisplayInfo withMass(double resolvedMass) {
        return new CargoDisplayInfo(
            this.cargoBoxId,
            this.cargoDefinitionId,
            this.title,
            this.cargoType,
            this.cargoLevel,
            this.cargoUnits,
            this.affixIds,
            this.affixNameKeys,
            this.baseBuyPrice,
            this.baseSellPrice,
            this.licenseExperience,
            this.currencyId,
            this.maxOwned,
            this.integrity,
            this.maxIntegrity,
            this.integrityRatio,
            this.status,
            this.invalidReason,
            this.purchaseCurrencyId,
            this.purchasePrice,
            Double.isFinite(resolvedMass) && resolvedMass >= 0.0D ? resolvedMass : this.mass,
            this.spawnGameTime,
            this.ownerId
        );
    }

    public String purchasePriceText() {
        if (this.purchaseCurrencyId.isBlank() && this.purchasePrice <= 0) {
            return "-";
        }
        return priceText(this.purchaseCurrencyId, this.purchasePrice);
    }

    public String definitionCurrencyText() {
        if (this.currencyId.isBlank()) {
            return "-";
        }
        return currencyName(this.currencyId);
    }

    public String integrityText() {
        if (!hasIntegrity()) {
            return "-";
        }
        return String.format(java.util.Locale.ROOT, "%.0f%% (%.0f / %.0f)", this.integrityRatio * 100.0D, this.integrity, this.maxIntegrity);
    }

    public boolean hasIntegrity() {
        return this.maxIntegrity > 0.0D && this.integrityRatio >= 0.0D;
    }

    public long remainingTimeTicks(ServerLevel level, CargoRuntimeSavedData.Entry runtimeEntry) {
        long deadline = timeLimitDeadline(runtimeEntry);
        if (deadline <= 0L || level == null) {
            return -1L;
        }
        return Math.max(0L, deadline - level.getGameTime());
    }

    public String statusArg() {
        if (!"invalid".equalsIgnoreCase(this.status)) {
            return CargoInfoTextArg.key("item.cargoverse.cargo_info.status.active");
        }
        String reasonKey = invalidReasonKey(this.invalidReason);
        if (reasonKey != null) {
            return CargoInfoTextArg.key(reasonKey);
        }
        return this.invalidReason.isBlank()
            ? CargoInfoTextArg.key("item.cargoverse.cargo_info.status.invalid")
            : this.invalidReason;
    }

    public int expectedLicenseExperience() {
        if ("invalid".equalsIgnoreCase(this.status)) {
            return 0;
        }
        return CargoIntegrityReward.apply(this.licenseExperience, this.integrityRatio);
    }

    public String affixDisplayText(String noneText, String separator) {
        if (this.affixNameKeys.isEmpty()) {
            return noneText;
        }
        List<String> names = new ArrayList<>();
        for (String key : this.affixNameKeys) {
            names.add(key.startsWith("affix.") ? net.minecraft.network.chat.Component.translatable(key).getString() : key);
        }
        return String.join(separator, names);
    }

    public static String priceText(String itemId, int count) {
        if (safe(itemId).isBlank() || count <= 0) {
            return CargoInfoTextArg.key("item.cargoverse.cargo_info.price.free");
        }
        return currencyName(itemId) + " x" + count;
    }

    public static String currencyName(String currencyId) {
        String resolved = CurrencyService.displayName(currencyId);
        if (!safe(resolved).equals(safe(currencyId))) {
            return resolved;
        }
        ResourceLocation id = ResourceLocation.tryParse(safe(currencyId));
        if (id == null) {
            return safe(currencyId).isBlank() ? "-" : safe(currencyId);
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return currencyId;
        }
        return item.getDescription().getString();
    }

    public static String invalidReasonKey(String invalidReason) {
        return switch (invalidReason == null ? "" : invalidReason) {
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

    private static List<String> snapshotAffixNameKeys(CargoInstanceSnapshot snapshot, List<String> affixIds) {
        if (snapshot == null || affixIds == null || affixIds.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String affixId : affixIds) {
            out.add(affixNameKey(snapshot.affixDefinition(affixId), affixId));
        }
        return out;
    }

    private static String affixNameKey(CargoAffixDefinition affix, String affixId) {
        if (affix == null || affix.type() == null) {
            return safe(affixId);
        }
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
            default -> safe(affixId);
        };
    }

    private static long timeLimitDeadline(CargoRuntimeSavedData.Entry runtimeEntry) {
        CargoAffixDefinition timeLimit = runtimeEntry == null || runtimeEntry.snapshot() == null
            ? null
            : runtimeEntry.snapshot().affixDefinition("time_limit");
        if (timeLimit == null || runtimeEntry == null) {
            return 0L;
        }

        CompoundTag state = runtimeEntry.affixState().getCompound("cargoverse:time_limit");
        if (state.contains("deadlineGameTime", Tag.TAG_LONG)) {
            return state.getLong("deadlineGameTime");
        }
        int limitTicks = Math.max(20, timeLimit.paramAsInt("time_limit_ticks", 24000));
        return runtimeEntry.spawnGameTime() + limitTicks;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            String safe = safe(value);
            if (!safe.isBlank()) {
                return safe;
            }
        }
        return "";
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public static final class CargoInfoTextArg {
        private static final String PREFIX = "@@";

        private CargoInfoTextArg() {
        }

        public static String key(String key) {
            return PREFIX + key;
        }
    }
}
