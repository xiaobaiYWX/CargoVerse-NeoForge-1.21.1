package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ClimateDurationAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     ServerShip ship,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        int maxDurationTicks = Math.max(20, definition.paramAsInt("max_duration_ticks", 200));
        Set<String> disallowed = normalize(definition.paramAsStringList("disallowed_climates"));
        if (disallowed.isEmpty()) {
            String legacy = normalizeSingle(definition.paramAsString("disallowed_climate", ""));
            if (!legacy.isBlank()) {
                disallowed.add(legacy);
            }
        }
        if (disallowed.isEmpty()) {
            return;
        }

        Vector3dc position = ship.getTransform().getPositionInWorld();
        BlockPos pos = position == null
            ? BlockPos.ZERO
            : BlockPos.containing(position.x(), position.y(), position.z());

        String climate = classify(level, pos);
        affixState.putString("lastClimate", climate);

        int violationTicks = affixState.contains("violationTicks") ? affixState.getInt("violationTicks") : 0;
        if (disallowed.contains(climate)) {
            violationTicks += CargoAffixTicker.TICK_INTERVAL;
        } else {
            violationTicks = 0;
        }
        affixState.putInt("violationTicks", violationTicks);
        runtime.setAffixState(definition.id().toString(), affixState);

        if (violationTicks >= maxDurationTicks) {
            runtime.setInvalid("climate_violation");
        }
    }

    private static String classify(ServerLevel level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        if (biome.coldEnoughToSnow(pos)) {
            return "cold";
        }
        if (!biome.hasPrecipitation()) {
            return "hot";
        }
        return "temperate";
    }

    private static Set<String> normalize(List<String> raw) {
        Set<String> out = new HashSet<>();
        for (String value : raw) {
            String normalized = normalizeSingle(value);
            if (!normalized.isBlank()) {
                out.add(normalized);
            }
        }
        return out;
    }

    private static String normalizeSingle(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
