package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.physics.MassTrimSettings;
import cn.or15.cargoverse.registry.ModBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Isolated coverage of Sable's native state-based mass, center and inertia updates. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class MassTrimPhysicsGameTests {
    private static final String TEMPLATE = "rail_empty";

    private MassTrimPhysicsGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = "sable_mass_trim", setupTicks = 5, timeoutTicks = 40)
    public static void massTrimChangesLiveMassCenterAndInertiaWithoutRebuildingTheBody(GameTestHelper helper) {
        ServerSubLevel body = SableTestHelper.spawnSubLevel(
            SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, new Vector3d(4, 2, 4)), accessor -> {
                // Keep the zero-mass receiver physically connected; Sable splits detached components.
                for (int x = 0; x < 4; x++) {
                    accessor.setBlock(new BlockPos(x, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                }
                accessor.setBlock(new BlockPos(4, 0, 0),
                    ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
            });
        BlockPos trimPos = body.getPlot().getCenterBlock().offset(4, 0, 0);
        double[] baseline = new double[2];
        AtomicReference<Vector3d> originalCenter = new AtomicReference<>();
        helper.runAtTickTime(3, () -> {
            var tracker = body.getMassTracker();
            baseline[0] = tracker.getMass();
            baseline[1] = tracker.getInertiaTensor().m11();
            originalCenter.set(new Vector3d(tracker.getCenterOfMass()));
            helper.assertTrue(baseline[0] > 0, "Mass-trim fixture has no structural anchor mass");
            helper.assertTrue(helper.getLevel().getBlockState(trimPos).is(ModBlocks.MASS_TRIM_BLOCK.get()),
                "Fixture mass-trim block is not at " + trimPos + "; bounds=" + body.getPlot().getBoundingBox());
            helper.getLevel().setBlock(trimPos,
                ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState().setValue(MassTrimBlock.MASS, 15), Block.UPDATE_CLIENTS);
        });
        helper.runAtTickTime(5, () -> {
            var tracker = body.getMassTracker();
            helper.assertTrue(Math.abs(tracker.getMass() - baseline[0] - 15) < 0.001,
                "Live Sable mass did not gain exactly 15 Kpg: " + tracker.getMass()
                    + "; state=" + helper.getLevel().getBlockState(trimPos)
                    + "; self=" + body.getSelfMassTracker().getMass()
                    + "; stateMass=" + dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper
                        .getMass(helper.getLevel(), trimPos, helper.getLevel().getBlockState(trimPos)));
            var expected = new Vector3d(originalCenter.get()).mul(baseline[0])
                .add(new Vector3d(trimPos.getX() + 0.5, trimPos.getY() + 0.5, trimPos.getZ() + 0.5).mul(15))
                .div(baseline[0] + 15);
            helper.assertTrue(tracker.getCenterOfMass().distance(expected) < 0.001, "Live center of mass was not refreshed");
            helper.assertTrue(tracker.getInertiaTensor().m11() > baseline[1], "Live rotational inertia was not refreshed");
            helper.getLevel().setBlock(trimPos,
                ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState().setValue(MassTrimBlock.MASS, 3), Block.UPDATE_CLIENTS);
        });
        helper.runAtTickTime(7, () -> {
            helper.assertTrue(Math.abs(body.getMassTracker().getMass() - baseline[0] - 3) < 0.001,
                "Lowering signal accumulated mass instead of replacing it");
            helper.getLevel().setBlock(trimPos, ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        helper.runAtTickTime(9, () -> {
            var tracker = body.getMassTracker();
            helper.assertTrue(Math.abs(tracker.getMass() - baseline[0]) < 0.001, "Zero signal retained ballast mass");
            helper.assertTrue(tracker.getCenterOfMass().distance(originalCenter.get()) < 0.001,
                "Zero signal did not restore the original center");
            helper.assertTrue(Math.abs(tracker.getInertiaTensor().m11() - baseline[1]) < 0.001,
                "Zero signal retained ballast inertia");
            var trim = (MassTrimBlockEntity) helper.getLevel().getBlockEntity(trimPos);
            trim.setSettings(new MassTrimSettings(0, 10, 50, 150));
        });
        helper.runAtTickTime(11, () -> {
            helper.assertTrue(Math.abs(body.getMassTracker().getMass() - baseline[0] - 50) < 0.001,
                "Editing the mapping didn't publish the new mass to the moving body");
            helper.getLevel().removeBlock(trimPos, false);
        });
        helper.runAtTickTime(13, () -> {
            helper.assertTrue(Math.abs(body.getMassTracker().getMass() - baseline[0]) < 0.001,
                "Removing powered ballast retained ghost mass");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_mass_trim_assembly", setupTicks = 5, timeoutTicks = 40)
    public static void assembledMassTrimKeepsItsMapping(GameTestHelper helper) {
        var level = helper.getLevel();
        var trimPos = helper.absolutePos(new BlockPos(4, 2, 4));
        var anchor = trimPos.east();
        level.setBlockAndUpdate(anchor, Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(trimPos, ModBlocks.MASS_TRIM_BLOCK.get().defaultBlockState());
        var mapping = new MassTrimSettings(0, 10, 50, 150);
        ((MassTrimBlockEntity) level.getBlockEntity(trimPos)).setSettings(mapping);

        var blocks = List.of(trimPos, anchor);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, trimPos, blocks, BoundingBox3i.from(blocks));
        helper.assertTrue(body != null, "Ballast assembly failed");
        helper.runAfterDelay(4, () -> {
            var movedPos = body.getPlot().getCenterBlock();
            helper.assertTrue(level.getBlockEntity(movedPos) instanceof MassTrimBlockEntity trim
                && trim.settings().equals(mapping), "Assembly lost the configured mapping");
            helper.assertTrue(level.getBlockState(movedPos).getValue(MassTrimBlock.MASS) == 50,
                "Assembly lost the configured minimum mass");
            helper.succeed();
        });
    }
}
