package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;

public final class FlammableAffixHandler implements CargoAffixHandler {
    private static final double MAX_TEMPERATURE = 1_000_000.0D;

    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     CargoRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState,
                     int elapsedTicks) {
        BlockPos pos = CargoAffixPosition.sample(cargoBox, physicsState);
        double temperature = clamp(affixState.getDouble("temperature"), 0.0D, MAX_TEMPERATURE);
        boolean burning = affixState.getBoolean("burning");

        if (isInWater(level, pos)) {
            updateState(runtime, definition, affixState, 0.0D, false);
            return;
        }

        double elapsedSeconds = Math.max(0, elapsedTicks) / 20.0D;
        if (burning) {
            double damage = Math.max(0.0D, definition.paramAsDouble("burning_damage_per_second", 2.0D));
            runtime.damageIntegrity(damage * elapsedSeconds, "fire_damage");
            return;
        }

        double deltaPerSecond = 0.0D;
        int sunlightThreshold = clampInt(definition.paramAsInt("sunlight_threshold", 12), 0, 15);
        int effectiveSkyLight = Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
        boolean strongSunlight = level.canSeeSky(pos.above()) && effectiveSkyLight >= sunlightThreshold;
        if (strongSunlight) {
            deltaPerSecond += Math.max(0.0D, definition.paramAsDouble("sunlight_heat_per_second", 1.0D));
        } else {
            deltaPerSecond -= Math.max(0.0D, definition.paramAsDouble("shade_cooling_per_second", 0.5D));
        }

        float biomeTemperature = level.getBiome(pos).value().getBaseTemperature();
        double hotThreshold = definition.paramAsDouble("hot_biome_temperature_threshold", 1.5D);
        double coldThreshold = definition.paramAsDouble("cold_biome_temperature_threshold", 0.15D);
        if (biomeTemperature >= hotThreshold) {
            deltaPerSecond += Math.max(0.0D, definition.paramAsDouble("hot_biome_heat_per_second", 1.0D));
        } else if (biomeTemperature <= coldThreshold) {
            deltaPerSecond -= Math.max(0.0D, definition.paramAsDouble("cold_biome_cooling_per_second", 1.0D));
        }

        double ignitionTemperature = clamp(
            definition.paramAsDouble("ignition_temperature", 100.0D), 0.001D, MAX_TEMPERATURE
        );
        double nextTemperature = clamp(temperature + deltaPerSecond * elapsedSeconds, 0.0D, ignitionTemperature);
        updateState(runtime, definition, affixState, nextTemperature, nextTemperature >= ignitionTemperature);
    }

    private static void updateState(CargoAffixRuntime runtime,
                                    CargoAffixDefinition definition,
                                    CompoundTag state,
                                    double temperature,
                                    boolean burning) {
        CompoundTag next = state.copy();
        next.putDouble("temperature", temperature);
        next.putBoolean("burning", burning);
        runtime.setAffixState(definition.id().toString(), next);
    }

    private static boolean isInWater(ServerLevel level, BlockPos center) {
        return level.getFluidState(center).is(FluidTags.WATER)
            || level.getFluidState(center.below()).is(FluidTags.WATER)
            || level.getFluidState(center.above()).is(FluidTags.WATER)
            || level.getFluidState(center.north()).is(FluidTags.WATER)
            || level.getFluidState(center.south()).is(FluidTags.WATER)
            || level.getFluidState(center.east()).is(FluidTags.WATER)
            || level.getFluidState(center.west()).is(FluidTags.WATER);
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
