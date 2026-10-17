package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Read-only HUD projection of the current authoritative equipment and load, never legacy view NBT. */
public record CargoDisplayInfo(
    String title,
    String cargoName,
    int cargoUnits,
    List<String> affixNameKeys,
    long purchasePrice,
    double mass,
    double integrity,
    double maxIntegrity,
    double integrityRatio,
    long deadlineGameTime,
    String ownerId
) {
    public static CargoDisplayInfo fromInstance(CargoContainerInstance asset) {
        if (asset == null) throw new IllegalArgumentException("asset");
        CargoLoad load = asset.load();
        boolean loaded = asset.hasCargo();
        List<String> affixes = loaded ? CargoAffixHelper.parseAffixIds(load.affixIdsRaw()) : List.of();
        return new CargoDisplayInfo(
            asset.displayName(),
            loaded ? firstNonBlank(load.good().displayName(), load.goodId()) : "",
            loaded ? load.units() : 0,
            affixNameKeys(load.good(), affixes),
            (long) asset.container().purchasePrice() + (loaded ? load.acquisitionCost() : 0L),
            asset.totalMass(),
            loaded ? load.integrity() : 0.0D, loaded ? load.maxIntegrity() : 0.0D,
            loaded ? load.integrityRatio() : -1.0D,
            loaded ? timeLimitDeadline(load, affixes) : 0L, asset.ownerId().toString());
    }

    public boolean hasCargo() { return cargoUnits > 0; }

    public String integrityText() {
        return maxIntegrity <= 0.0D || integrityRatio < 0.0D ? "-"
            : String.format(Locale.ROOT, "%.0f%% (%.0f / %.0f)",
                integrityRatio * 100.0D, integrity, maxIntegrity);
    }

    public long remainingTimeTicks(long gameTime) {
        return deadlineGameTime <= 0L ? -1L : Math.max(0L, deadlineGameTime - Math.max(0L, gameTime));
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

    private static long timeLimitDeadline(CargoLoad load, List<String> affixes) {
        for (String id : affixes) {
            CargoAffixDefinition definition = load.good().affixDefinition(id);
            if (definition == null || !"time_limit".equals(definition.type())) continue;
            CompoundTag state = load.affixState().getCompound(definition.id().toString());
            long savedDeadline = state.contains("deadlineGameTime", Tag.TAG_LONG)
                ? state.getLong("deadlineGameTime") : 0L;
            if (savedDeadline > 0L) return savedDeadline;
            long duration = Math.max(20, definition.paramAsInt("time_limit_ticks", 24000));
            return load.loadedGameTime() > Long.MAX_VALUE - duration
                ? Long.MAX_VALUE : load.loadedGameTime() + duration;
        }
        return 0L;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) if (!safe(value).isBlank()) return safe(value);
        return "";
    }
    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
