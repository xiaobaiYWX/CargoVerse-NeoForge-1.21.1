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
    private static final TransportEnvironmentSampler.Inputs READOUT =
        new TransportEnvironmentSampler.Inputs(true,true,true,true,false);

    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void biomeClimateIgnoresAdjacentLightAndFluids(GameTestHelper helper) {
        var p=new BlockPos(5,2,5);
        helper.setBlock(p,Blocks.AIR);
        var point=center(helper,p);
        var base=TransportEnvironmentSampler.sample(helper.getLevel(),point,READOUT,TransportCalibration.DEFAULT);
        helper.setBlock(p.east(),Blocks.SEA_LANTERN);
        helper.setBlock(p.west(),Blocks.WATER);
        helper.setBlock(p.north(),Blocks.LAVA);
        var changed=TransportEnvironmentSampler.sample(helper.getLevel(),point,READOUT,TransportCalibration.DEFAULT);
        helper.assertTrue(base.climate()!=null && base.climate().equals(changed.climate()),"Nearby blocks changed biome climate");
        helper.assertTrue(Boolean.FALSE.equals(TransportEnvironmentSampler.waterAt(helper.getLevel(),point)),"Adjacent water counted as immersion");
        helper.setBlock(p,Blocks.WATER);
        helper.assertTrue(Boolean.TRUE.equals(TransportEnvironmentSampler.waterAt(helper.getLevel(),point)),"Water inside the probe was missed");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void unreadableProbeDoesNotLoadAChunkOrInventAnEnvironment(GameTestHelper helper) {
        var point=new Vector3d(29_000_000.5,100,29_000_000.5);
        var pos=BlockPos.containing(point.x,point.y,point.z);
        var raw=TransportEnvironmentSampler.sample(helper.getLevel(),point,READOUT,TransportCalibration.DEFAULT);
        helper.assertTrue(raw.climate()==null && raw.legacyPressure()==null && raw.raining()==null && raw.brightness()==null,
            "An unloaded chunk supplied a reading");
        helper.assertTrue(!helper.getLevel().getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4),"Observation loaded a chunk");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=30, batch="transport_model")
    public static void legacyPressureUsesTheExactParentWorldPoint(GameTestHelper helper) {
        var point=center(helper,new BlockPos(5,2,5));
        double expected=dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getAirPressure(helper.getLevel(),point);
        var raw=TransportEnvironmentSampler.sample(helper.getLevel(),point,new TransportEnvironmentSampler.Inputs(false,true,false,false,false),TransportCalibration.DEFAULT);
        helper.assertTrue(raw.legacyPressure()!=null && raw.legacyPressure()==expected &&
            raw.climate()==null && raw.raining()==null && raw.brightness()==null,"Legacy pressure sampling read the wrong inputs");
        helper.succeed();
    }
    private static Vector3d center(GameTestHelper helper, BlockPos p) {
        var absolute = helper.absolutePos(p); return new Vector3d(absolute.getX() + .5, absolute.getY() + .5, absolute.getZ() + .5);
    }
}
