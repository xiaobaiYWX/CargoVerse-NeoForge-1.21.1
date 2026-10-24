package cn.or15.cargoverse.cargo.transport.model;

import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import org.joml.Vector3dc;
import java.util.ArrayList;
import java.util.List;

/** Read-only runtime environment input. Caller supplies the transformed template center in the parent world. */
public final class TransportEnvironmentSampler {
    private TransportEnvironmentSampler() {}
    public record Raw(long tick, String dimension, double x, double y, double z, Double biomeTemperature,
                      Integer effectiveSkyLight, Boolean rainContact, Boolean waterContact, Boolean heatContact,
                      Integer brightness, Double pressure) {
        public Double temperature(TransportCalibration calibration) {
            if (biomeTemperature == null || effectiveSkyLight == null || rainContact == null || waterContact == null || heatContact == null) return null;
            double value = calibration.environment().temperature(biomeTemperature, effectiveSkyLight, rainContact, waterContact, heatContact,
                calibration.environment().dimensionBases().get(dimension));
            return Double.isFinite(value) && Math.abs(value) <= TransportProperties.MAX_TICKS ? value : null;
        }
        public TransportObservation observation(String carrierKey, TransportCalibration calibration,
                                                 Boolean scatteringMotion, TransportObservation.ImpactEvent impact) {
            return new TransportObservation(tick, dimension + "/" + carrierKey, temperature(calibration), pressure,
                waterContact, brightness, scatteringMotion, impact);
        }
    }
    public record Measurement(String calibrationVersion, Raw raw, Double temperature) {}
    public static Measurement measurement(Raw raw, TransportCalibration calibration) {
        return new Measurement(calibration.version(), raw, raw.temperature(calibration));
    }
    public static Raw sample(ServerLevel level, Vector3dc worldCenter) {
        if (level == null || worldCenter == null || !Double.isFinite(worldCenter.x()) || !Double.isFinite(worldCenter.y()) || !Double.isFinite(worldCenter.z()))
            throw new IllegalArgumentException("Finite parent-world template center required");
        long tick = level.getServer().overworld().getGameTime();
        String dimension = level.dimension().location().toString();
        BlockPos center = BlockPos.containing(worldCenter.x(), worldCenter.y(), worldCenter.z());
        if (!readable(level, center)) return new Raw(tick, dimension, worldCenter.x(), worldCenter.y(), worldCenter.z(), null, null, null, null, null, null, null);
        double biome = level.getBiome(center).value().getBaseTemperature();
        int sky = level.canSeeSky(center) ? Math.clamp(level.getBrightness(LightLayer.SKY, center) - level.getSkyDarken(), 0, 15) : 0;
        boolean rain = level.isRainingAt(center);
        List<BlockPos> positions = new ArrayList<>(7); positions.add(center);
        for (Direction direction : Direction.values()) positions.add(center.relative(direction));
        boolean neighborhoodLoaded = positions.stream().allMatch(p -> readable(level, p));
        Boolean water = null, heat = null;
        if (neighborhoodLoaded) {
            water = false; heat = false;
            for (BlockPos pos : positions) {
                var fluid = level.getFluidState(pos); var block = level.getBlockState(pos);
                water |= fluid.is(FluidTags.WATER);
                heat |= fluid.is(FluidTags.LAVA) || block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE)
                    || block.getBlock() instanceof CampfireBlock && block.getValue(CampfireBlock.LIT);
            }
        }
        Double pressure = null;
        try {
            double sampledPressure = DimensionPhysicsData.getAirPressure(level, worldCenter);
            if (Double.isFinite(sampledPressure) && sampledPressure >= 0 && sampledPressure <= TransportProperties.MAX_TICKS) pressure = sampledPressure;
        } catch (RuntimeException unavailablePressure) {
            // A failed pressure source does not invalidate independently observed water/light/TU inputs.
        }
        return new Raw(tick, dimension, worldCenter.x(), worldCenter.y(), worldCenter.z(), Double.isFinite(biome) ? biome : null,
            sky, rain, water, heat, Math.clamp(level.getMaxLocalRawBrightness(center), 0, 15), pressure);
    }
    private static boolean readable(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
