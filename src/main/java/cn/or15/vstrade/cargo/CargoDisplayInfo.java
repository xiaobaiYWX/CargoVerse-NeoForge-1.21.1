package cn.or15.vstrade.cargo;

import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.trade.CargoIntegrityReward;
import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.currency.CurrencyService;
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
    public static CargoDisplayInfo fromDefinition(CargoDefinition definition, CargoStructurePreviewSnapshot preview) {
        return fromDefinition(definition, preview, definition == null ? CargoType.NONE.id() : definition.cargoType());
    }

    public static CargoDisplayInfo fromDefinition(CargoDefinition definition, CargoStructurePreviewSnapshot preview, String cargoType) {
        CargoStructurePreviewSnapshot safePreview = preview == null ? CargoStructurePreviewSnapshot.EMPTY : preview;
        if (definition == null) {
            return empty();
        }
        boolean hasIntegrity = !definition.variant(cargoType).affixes().isEmpty();
        double maxIntegrity = hasIntegrity ? definition.maxIntegrity() : 0.0D;
        return new CargoDisplayInfo(
            -1L,
            definition.id().toString(),
            safe(definition.displayName()).isBlank() ? definition.id().toString() : safe(definition.displayName()),
            CargoType.normalize(cargoType),
            CargoLevel.normalize(definition.cargoLevel()),
            definition.cargoUnits(cargoType),
            List.copyOf(definition.variant(cargoType).affixes()),
            affixNameKeys(definition, definition.variant(cargoType).affixes()),
            definition.variant(cargoType).baseBuyPrice(),
            definition.variant(cargoType).baseSellPrice(),
            definition.variant(cargoType).licenseExperience(),
            safe(definition.currencyId()),
            definition.maxOwned(),
            maxIntegrity,
            maxIntegrity,
            hasIntegrity ? 1.0D : -1.0D,
            "active",
            "",
            "",
            0,
            safePreview.mass(),
            0L,
            ""
        );
    }

    public static CargoDisplayInfo fromInstance(ServerLevel level,
                                                long cargoBoxId,
                                                CargoBoxSavedData.CargoBoxEntry boxEntry,
                                                CargoRuntimeSavedData.Entry runtimeEntry) {
        String definitionId = firstNonBlank(runtimeEntry == null ? "" : runtimeEntry.cargoDefinitionId(), boxEntry == null ? "" : boxEntry.presetId());
        CargoDefinition definition = definitionId.isBlank() ? null : CargoDefinitionReloadListener.INSTANCE.get(definitionId);
        CargoStructurePreviewSnapshot preview = level == null || definition == null ? CargoStructurePreviewSnapshot.EMPTY : CargoStructurePreviewSnapshot.read(level, definition);
        return fromInstance(cargoBoxId, boxEntry, runtimeEntry, definition, preview);
    }

    public static CargoDisplayInfo fromInstance(long cargoBoxId,
                                                CargoBoxSavedData.CargoBoxEntry boxEntry,
                                                CargoRuntimeSavedData.Entry runtimeEntry,
                                                CargoDefinition definition,
                                                CargoStructurePreviewSnapshot preview) {
        CargoStructurePreviewSnapshot safePreview = preview == null ? CargoStructurePreviewSnapshot.EMPTY : preview;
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
                firstNonBlank(snapshot.displayName(), runtimeEntry.spawnedCargoName(), runtimeEntry.cargoDefinitionId()),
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
        String definitionId = firstNonBlank(
            runtimeEntry == null ? "" : runtimeEntry.cargoDefinitionId(),
            boxEntry == null ? "" : boxEntry.presetId(),
            definition == null ? "" : definition.id().toString()
        );
        String title = resolveTitle(definition, boxEntry, runtimeEntry, definitionId);
        String cargoType = CargoType.normalize(firstNonBlank(boxEntry == null ? "" : boxEntry.cargoType(), definition == null ? "" : definition.cargoType()));
        String cargoLevel = CargoLevel.normalize(firstNonBlank(
            runtimeEntry == null ? "" : runtimeEntry.cargoLevel(),
            boxEntry == null ? "" : boxEntry.cargoLevel(),
            definition == null ? "" : definition.cargoLevel()
        ));
        String affixRaw = firstNonBlank(runtimeEntry == null ? "" : runtimeEntry.affixIdsRaw(), boxEntry == null ? "" : boxEntry.affixIdsRaw());
        List<String> affixIds = CargoAffixHelper.parseAffixIds(affixRaw);
        boolean hasIntegrity = !affixIds.isEmpty();
        double fallbackMaxIntegrity = !hasIntegrity ? 0.0D : definition == null ? 100.0D : definition.maxIntegrity();
        double maxIntegrity = !hasIntegrity ? 0.0D : runtimeEntry == null ? fallbackMaxIntegrity : runtimeEntry.maxIntegrity();
        double integrity = runtimeEntry == null ? maxIntegrity : runtimeEntry.integrity();
        double ratio = maxIntegrity <= 0.0D ? -1.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
        String status = firstNonBlank(runtimeEntry == null ? "" : runtimeEntry.status(), boxEntry == null ? "" : boxEntry.status(), "active");
        String invalidReason = firstNonBlank(runtimeEntry == null ? "" : runtimeEntry.invalidReason(), boxEntry == null ? "" : boxEntry.invalidReason());
        return new CargoDisplayInfo(
            cargoBoxId,
            definitionId,
            title,
            cargoType,
            cargoLevel,
            definition == null
                ? CargoValueConstantsReloadListener.INSTANCE.get().cargoLevel(cargoLevel).cargoUnits()
                : definition.cargoUnits(cargoType),
            affixIds,
            affixNameKeys(definition, affixIds),
            definition == null ? 0 : definition.variant(cargoType).baseBuyPrice(),
            definition == null ? 0 : definition.variant(cargoType).baseSellPrice(),
            definition == null ? 0 : definition.variant(cargoType).licenseExperience(),
            definition == null ? "" : safe(definition.currencyId()),
            definition == null ? 1 : definition.maxOwned(),
            integrity,
            maxIntegrity,
            ratio,
            status,
            invalidReason,
            boxEntry == null ? "" : safe(boxEntry.purchaseCurrencyId()),
            boxEntry == null ? 0 : Math.max(0, boxEntry.purchasePrice()),
            safePreview.mass(),
            runtimeEntry == null ? (boxEntry == null ? 0L : boxEntry.createdGameTime()) : runtimeEntry.spawnGameTime(),
            firstNonBlank(boxEntry == null ? "" : boxEntry.ownerId(), runtimeEntry == null ? "" : String.valueOf(runtimeEntry.ownerId()))
        );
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

    public static CargoDisplayInfo fromSnapshot(long cargoBoxId,
                                                String cargoDefinitionId,
                                                String title,
                                                String cargoType,
                                                String cargoLevel,
                                                String status,
                                                double integrity,
                                                double maxIntegrity,
                                                double integrityRatio,
                                                String purchaseCurrencyId,
                                                int purchasePrice,
                                                int licenseExperience,
                                                long spawnGameTime,
                                                double mass,
                                                CargoStructurePreviewSnapshot preview) {
        CargoStructurePreviewSnapshot safePreview = preview == null ? CargoStructurePreviewSnapshot.EMPTY : preview;
        return new CargoDisplayInfo(
            cargoBoxId,
            safe(cargoDefinitionId),
            safe(title).isBlank() ? safe(cargoDefinitionId) : safe(title),
            CargoType.normalize(cargoType),
            CargoLevel.normalize(cargoLevel),
            resolvedCargoUnits(cargoDefinitionId, cargoType, cargoLevel),
            List.of(),
            List.of(),
            0,
            0,
            licenseExperience,
            "",
            1,
            integrity,
            maxIntegrity,
            integrityRatio < 0.0D ? -1.0D : Math.min(1.0D, integrityRatio),
            safe(status).isBlank() ? "active" : safe(status),
            "",
            safe(purchaseCurrencyId),
            Math.max(0, purchasePrice),
            Double.isFinite(mass) && mass >= 0.0D ? mass : safePreview.mass(),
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

    private static int resolvedCargoUnits(String cargoDefinitionId, String cargoType, String cargoLevel) {
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safe(cargoDefinitionId));
        return definition == null
            ? CargoValueConstantsReloadListener.INSTANCE.get().cargoLevel(cargoLevel).cargoUnits()
            : definition.cargoUnits(cargoType);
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

    public long remainingTimeTicks(ServerLevel level, CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry boxEntry, CargoRuntimeSavedData.Entry runtimeEntry) {
        long deadline = timeLimitDeadline(definition, boxEntry, runtimeEntry);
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

    private static List<String> affixNameKeys(CargoDefinition definition, List<String> affixIds) {
        if (affixIds == null || affixIds.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String affixId : affixIds) {
            CargoAffixDefinition affix = definition == null ? null : definition.inlineAffix(affixId);
            out.add(affixNameKey(affix, affixId));
        }
        return out;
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

    private static String resolveTitle(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry boxEntry, CargoRuntimeSavedData.Entry runtimeEntry, String fallback) {
        return firstNonBlank(
            definition == null ? "" : definition.displayName(),
            runtimeEntry == null ? "" : runtimeEntry.spawnedCargoName(),
            boxEntry == null ? "" : boxEntry.customName(),
            fallback
        );
    }

    private static long timeLimitDeadline(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry boxEntry, CargoRuntimeSavedData.Entry runtimeEntry) {
        CargoAffixDefinition timeLimit = runtimeEntry != null && runtimeEntry.snapshot() != null
            ? runtimeEntry.snapshot().affixDefinition("time_limit")
            : timeLimitAffix(definition, boxEntry, runtimeEntry);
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

    private static CargoAffixDefinition timeLimitAffix(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry boxEntry, CargoRuntimeSavedData.Entry runtimeEntry) {
        if (definition == null) {
            return null;
        }
        String raw = firstNonBlank(runtimeEntry == null ? "" : runtimeEntry.affixIdsRaw(), boxEntry == null ? "" : boxEntry.affixIdsRaw());
        for (String affixId : CargoAffixHelper.parseAffixIds(raw)) {
            CargoAffixDefinition affix = definition.inlineAffix(affixId);
            if (affix != null && "time_limit".equals(affix.type())) {
                return affix;
            }
        }
        return null;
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
