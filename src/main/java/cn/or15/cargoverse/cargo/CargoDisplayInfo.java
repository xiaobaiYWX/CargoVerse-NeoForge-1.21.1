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
            loaded && !load.isQuarantined() ? load.option().displayName() : "",
            loaded ? load.units() : 0,
            affixNameKeys(load, affixes),
            (long) asset.container().purchasePrice() + (loaded ? load.acquisitionCost() : 0L),
            asset.totalMass(),
            loaded ? timeLimitDeadline(load, affixes) : 0L, asset.ownerId().toString());
    }

    public boolean hasCargo() { return cargoUnits > 0; }


    public long remainingTimeTicks(long gameTime) {
        return deadlineGameTime <= 0L ? -1L : Math.max(0L, deadlineGameTime - Math.max(0L, gameTime));
    }

    private static List<String> affixNameKeys(CargoLoad good, List<String> affixIds) {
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
        var clock=load.items() == null ? null : load.items().clock();
        if(clock == null) return 0;
        long duration=clock.schedule().protectionTicks();
        return clock.refreshedAt() > Long.MAX_VALUE-duration ? Long.MAX_VALUE : clock.refreshedAt()+duration;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) if (!safe(value).isBlank()) return safe(value);
        return "";
    }
    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
