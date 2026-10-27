package cn.or15.cargoverse.cargo.transport.model;

import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import org.joml.Vector3dc;

/** Read-only runtime environment input. Caller supplies the transformed template center in the parent world. */
public final class TransportEnvironmentSampler {
    private TransportEnvironmentSampler() {}
    private static final Direction[] NEIGHBORS=Direction.values();
    public record Inputs(boolean temperature,boolean pressure,boolean humidity,boolean light,boolean waterContact) {
        public static final Inputs ALL=new Inputs(true,true,true,true,true);
        public static Inputs forRules(TransportSnapshot r) {
            var p=r.properties();
            return new Inputs(p.needsTemperature(),r.needsPressure(),p.needsHumidity(),
                p.lightExposure()!=null || p.minimumLight()!=null,p.waterExposure()!=null);
        }
        public boolean any() { return temperature || pressure || humidity || light || waterContact; }
    }
    public record Raw(long tick, String dimension, double x, double y, double z, Double biomeTemperature,
                      Integer effectiveSkyLight, Boolean waterContact, Boolean heatContact,
                      Integer brightness, Double pressure, Double downfall, Biome.Precipitation precipitation) {
        public Raw(long tick,String dimension,double x,double y,double z,Double biomeTemperature,
                   Integer sky,Boolean water,Boolean heat,Integer brightness,Double pressure) {
            this(tick,dimension,x,y,z,biomeTemperature,sky,water,heat,brightness,pressure,null,null);
        }
        public Double humidity() {
            return downfall == null || precipitation == null || waterContact == null ? null
                : humidityIndex(downfall,precipitation,waterContact);
        }
        public Double temperature(TransportCalibration calibration) {
            if (biomeTemperature == null || effectiveSkyLight == null || waterContact == null || heatContact == null) return null;
            double value = calibration.environment().temperature(biomeTemperature, effectiveSkyLight, waterContact, heatContact,
                calibration.environment().dimensionBases().get(dimension));
            return Double.isFinite(value) && Math.abs(value) <= TransportProperties.MAX_TICKS ? value : null;
        }
        public TransportObservation observation(String carrierKey, TransportCalibration calibration,
                                                 Boolean scatteringMotion, TransportObservation.ImpactEvent impact) {
            return observation(carrierKey,calibration,scatteringMotion,impact,null);
        }
        public TransportObservation observation(String carrierKey, TransportCalibration calibration,
                                                 Boolean scatteringMotion, TransportObservation.ImpactEvent impact, Double tiltDegrees) {
            return new TransportObservation(tick, dimension + "/" + carrierKey, temperature(calibration), pressure,
                waterContact, brightness, scatteringMotion, impact,tiltDegrees,humidity());
        }
    }
    public static Raw sample(ServerLevel level, Vector3dc worldCenter) {
        return sample(level,worldCenter,Inputs.ALL);
    }
    public static Raw sample(ServerLevel level, Vector3dc worldCenter,Inputs inputs) {
        if (level == null || worldCenter == null || !Double.isFinite(worldCenter.x()) || !Double.isFinite(worldCenter.y()) || !Double.isFinite(worldCenter.z()))
            throw new IllegalArgumentException("Finite parent-world template center required");
        long tick = level.getServer().overworld().getGameTime();
        String dimension = level.dimension().location().toString();
        BlockPos center = BlockPos.containing(worldCenter.x(), worldCenter.y(), worldCenter.z());
        if (!inputs.any() || !readable(level, center)) return new Raw(tick, dimension, worldCenter.x(), worldCenter.y(), worldCenter.z(), null, null, null, null, null, null);
        var localBiome = inputs.temperature() || inputs.humidity()?level.getBiome(center).value():null;
        Double biome = inputs.temperature()? (double)localBiome.getBaseTemperature():null;
        Double downfall = inputs.humidity()? (double)localBiome.getModifiedClimateSettings().downfall():null;
        // Humidity follows local biome weather, not exposure to the sky or direct rain contact.
        var precipitation = !inputs.humidity()?null:level.isRaining()?localBiome.getPrecipitationAt(center):Biome.Precipitation.NONE;
        Integer sky = !inputs.temperature()?null:level.canSeeSky(center)?Math.clamp(level.getBrightness(LightLayer.SKY, center)-level.getSkyDarken(),0,15):0;
        Boolean water = null, heat = null;
        boolean needsWater=inputs.temperature() || inputs.humidity() || inputs.waterContact();
        if (needsWater) {
            water = false; heat = inputs.temperature()?false:null;
            for (int i=0;i<=NEIGHBORS.length;i++) {
                var pos=i==0?center:center.relative(NEIGHBORS[i-1]);
                if(!readable(level,pos)) { water=null; heat=null; break; }
                var fluid = level.getFluidState(pos);
                water |= fluid.is(FluidTags.WATER);
                if(inputs.temperature()) {
                    var block=level.getBlockState(pos);
                    heat |= fluid.is(FluidTags.LAVA) || block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE)
                        || block.getBlock() instanceof CampfireBlock && block.getValue(CampfireBlock.LIT);
                }
            }
        }
        Double pressure = null;
        if(inputs.pressure()) try {
            double sampledPressure = DimensionPhysicsData.getAirPressure(level, worldCenter);
            if (Double.isFinite(sampledPressure) && sampledPressure >= 0 && sampledPressure <= TransportProperties.MAX_TICKS) pressure = sampledPressure;
        } catch (RuntimeException unavailablePressure) {
            // A failed pressure source does not invalidate independently observed water/light/TU inputs.
        }
        return new Raw(tick, dimension, worldCenter.x(), worldCenter.y(), worldCenter.z(), biome!=null && Double.isFinite(biome) ? biome : null,
            sky, water, heat, inputs.light()?Math.clamp(level.getMaxLocalRawBrightness(center), 0, 15):null, pressure,
            downfall!=null && Double.isFinite(downfall) ? downfall : null, precipitation);
    }
    /** Game humidity index. Water changes the EXTERNAL boundary only; no internal state is written here. */
    public static double humidityIndex(double downfall, Biome.Precipitation precipitation, boolean water) {
        TransportProperties.finite(downfall);
        double base = 20 + 60 * Math.clamp(downfall,0,1);
        return water ? 100 : switch (precipitation) {
            case RAIN -> Math.max(base,90); case SNOW -> Math.max(base,80); case NONE -> base;
        };
    }
    private static boolean readable(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
