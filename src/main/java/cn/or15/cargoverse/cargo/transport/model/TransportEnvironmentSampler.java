package cn.or15.cargoverse.cargo.transport.model;

import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import org.joml.Vector3dc;

/** Reads only the external conditions needed at the transformed parent-world position. */
public final class TransportEnvironmentSampler {
    private TransportEnvironmentSampler() {}
    public record Inputs(boolean climate, boolean legacyPressure, boolean rain, boolean light, boolean waterContact) {
        public static Inputs forRules(TransportSnapshot rules) {
            var properties=rules.properties();
            var equipment=rules.capabilities();
            boolean dry=properties.keepDry()!=null && !equipment.hasWaterproofBody();
            return new Inputs(properties.needsTemperature() && !equipment.hasVacuumInsulation(),
                rules.needsPressure() && !properties.pressureUsesAltitude() && !equipment.hasPressureControl(),
                dry, properties.lightExposure()!=null || properties.minimumLight()!=null,
                dry || properties.waterExposure()!=null && equipment.sealingLevel()==0);
        }
    }
    public record Readings(Double climate, Double legacyPressure, Boolean raining, Integer brightness) {
        private static final Readings UNKNOWN=new Readings(null,null,null,null);
    }
    public static Readings sample(ServerLevel level, Vector3dc worldCenter, Inputs inputs, TransportCalibration calibration) {
        if(!inputs.climate() && !inputs.legacyPressure() && !inputs.rain() && !inputs.light()) return Readings.UNKNOWN;
        BlockPos center=BlockPos.containing(worldCenter.x(),worldCenter.y(),worldCenter.z());
        if(!loaded(level,center)) return Readings.UNKNOWN;
        boolean raining=inputs.rain() && level.isRaining();
        var biome=inputs.climate() || raining?level.getBiome(center).value():null;
        Double climate=inputs.climate()?calibration.environment().biomeTemperature(biome.getBaseTemperature()):null;
        Boolean rain=inputs.rain()?raining && biome.getPrecipitationAt(center)==Biome.Precipitation.RAIN:null;
        Integer light=inputs.light()?level.getMaxLocalRawBrightness(center):null;
        return new Readings(climate,inputs.legacyPressure()?legacyPressure(level,worldCenter):null,rain,light);
    }
    private static Double legacyPressure(ServerLevel level,Vector3dc point) {
        try {
            double pressure=DimensionPhysicsData.getAirPressure(level,point);
            return Double.isFinite(pressure) && pressure>=0 && pressure<=TransportProperties.MAX_TICKS?pressure:null;
        } catch (IllegalStateException | IllegalArgumentException unavailable) {
            return null;
        }
    }
    public static Boolean waterAt(ServerLevel level, Vector3dc point) {
        BlockPos pos=BlockPos.containing(point.x(),point.y(),point.z());
        if(level.isOutsideBuildHeight(pos)) return false;
        if(!loaded(level,pos)) return null;
        var fluid=level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && point.y()<pos.getY()+fluid.getHeight(level,pos);
    }
    private static boolean loaded(ServerLevel level,BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4);
    }
}
