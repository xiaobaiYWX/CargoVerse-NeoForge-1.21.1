package cn.or15.cargoverse.cargo.transport.model;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** Narrow integration tests; these fixtures do not certify final route or content balance. */
@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class TransportModelGameTests {
    private TransportModelGameTests() {}
    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void actualStaticWorldInputsSeparateLightWaterAndHeat(GameTestHelper helper) {
        BlockPos p = new BlockPos(5, 2, 5);
        for (var direction : net.minecraft.core.Direction.values()) helper.setBlock(p.relative(direction), Blocks.AIR);
        helper.setBlock(p, Blocks.AIR); helper.setBlock(p.east(), Blocks.SEA_LANTERN);
        var point = center(helper, p);
        var dry = TransportEnvironmentSampler.sample(helper.getLevel(), point);
        helper.assertTrue(Boolean.FALSE.equals(dry.heatContact()), "A lamp became a fire source");
        helper.assertTrue(dry.temperature(TransportCalibration.DEFAULT) != null, "Loaded static probe has no TU input");
        helper.setBlock(p.west(), Blocks.WATER);
        var wet = TransportEnvironmentSampler.sample(helper.getLevel(), point);
        helper.assertTrue(Boolean.TRUE.equals(wet.waterContact()), "Near-field water was not observed");
        double base = 20 + 20 * Math.clamp(wet.biomeTemperature(), -.5, 2);
        helper.assertTrue(Math.abs(wet.temperature(TransportCalibration.DEFAULT) - base) < 1e-8, "Water did not override solar contribution");
        helper.setBlock(p.north(), Blocks.LAVA);
        var heated = TransportEnvironmentSampler.sample(helper.getLevel(), point);
        helper.assertTrue(Boolean.TRUE.equals(heated.heatContact()) && heated.temperature(TransportCalibration.DEFAULT) == 100, "Direct heat did not take precedence");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void unreadableProbeDoesNotLoadAChunkOrInventAnEnvironment(GameTestHelper helper) {
        var point = new Vector3d(29_000_000.5, 100, 29_000_000.5);
        var pos = BlockPos.containing(point.x, point.y, point.z);
        helper.assertTrue(!helper.getLevel().getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4), "Probe fixture unexpectedly loaded");
        var raw = TransportEnvironmentSampler.sample(helper.getLevel(), point);
        helper.assertTrue(raw.temperature(TransportCalibration.DEFAULT) == null && raw.pressure() == null
            && raw.waterContact() == null && raw.brightness() == null, "Missing environment became a safe/default reading");
        helper.assertTrue(!helper.getLevel().getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4), "Observation force-loaded a chunk");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void pressureUsesTheExactParentWorldPointWithoutDisplayRounding(GameTestHelper helper) {
        var point = center(helper, new BlockPos(5, 2, 5));
        double expected = dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getAirPressure(helper.getLevel(), point);
        var raw = TransportEnvironmentSampler.sample(helper.getLevel(), point);
        helper.assertTrue(Double.isFinite(expected) && expected >= 0 && raw.pressure() != null && raw.pressure() == expected,
            "Pressure was rounded, inferred from height or discarded");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="transport_model")
    public static void inputMasksOnlyReadTheFactorsRequestedByTheCargo(GameTestHelper helper) {
        var point=center(helper,new BlockPos(5,2,5));
        var pressure=TransportEnvironmentSampler.sample(helper.getLevel(),point,new TransportEnvironmentSampler.Inputs(false,true,false,false,false));
        helper.assertTrue(pressure.pressure()!=null && pressure.biomeTemperature()==null && pressure.brightness()==null
            && pressure.waterContact()==null && pressure.heatContact()==null && pressure.precipitation()==null,
            "Pressure-only sampling still queried unrelated environment factors");
        var humidity=TransportEnvironmentSampler.sample(helper.getLevel(),point,new TransportEnvironmentSampler.Inputs(false,false,true,false,false));
        helper.assertTrue(humidity.humidity()!=null && humidity.pressure()==null && humidity.effectiveSkyLight()==null
            && humidity.biomeTemperature()==null && humidity.heatContact()==null,"Humidity-only sampling fetched temperature or pressure");
        var empty=TransportEnvironmentSampler.sample(helper.getLevel(),point,new TransportEnvironmentSampler.Inputs(false,false,false,false,false));
        helper.assertTrue(empty.temperature(TransportCalibration.DEFAULT)==null && empty.pressure()==null && empty.humidity()==null
            && empty.waterContact()==null && empty.brightness()==null,"Empty input mask invented readings");
        helper.succeed();
    }
    private static Vector3d center(GameTestHelper helper, BlockPos p) {
        var absolute = helper.absolutePos(p); return new Vector3d(absolute.getX() + .5, absolute.getY() + .5, absolute.getZ() + .5);
    }
}
