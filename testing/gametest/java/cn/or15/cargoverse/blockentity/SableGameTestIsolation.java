package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;

import java.util.List;

/** Removes Sable fixtures before the next independently batched GameTest starts. */
@GameTestHolder("cargoverse")
public final class SableGameTestIsolation {
    private SableGameTestIsolation() {
    }

    @BeforeBatch(batch = "sable_straight_rail_capture")
    @AfterBatch(batch = "sable_straight_rail_capture")
    public static void afterStraightRailCapture(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_01_lock")
    @AfterBatch(batch = "sable_ordinary_01_lock")
    public static void afterOrdinaryLock(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_02_restore_reject")
    @AfterBatch(batch = "sable_ordinary_02_restore_reject")
    public static void afterOrdinaryRestoreRejection(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_03_runtime_restore")
    @AfterBatch(batch = "sable_ordinary_03_runtime_restore")
    public static void afterOrdinaryRuntimeRestore(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_04_mass_refresh")
    @AfterBatch(batch = "sable_ordinary_04_mass_refresh")
    public static void afterOrdinaryMassRefresh(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_05_placement")
    @AfterBatch(batch = "sable_ordinary_05_placement")
    public static void afterOrdinaryPlacement(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_06_complete")
    @AfterBatch(batch = "sable_ordinary_06_complete")
    public static void afterOrdinaryComplete(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_07_frequency")
    @AfterBatch(batch = "sable_ordinary_07_frequency")
    public static void afterOrdinaryFrequency(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_ordinary_08_count_timeout")
    @AfterBatch(batch = "sable_ordinary_08_count_timeout")
    public static void afterOrdinaryCountTimeout(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_01_kinetics")
    @AfterBatch(batch = "sable_heavy_01_kinetics")
    public static void afterHeavyKinetics(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_02_capture")
    @AfterBatch(batch = "sable_heavy_02_capture")
    public static void afterHeavyCapture(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_03_restore")
    @AfterBatch(batch = "sable_heavy_03_restore")
    public static void afterHeavyRestore(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_04_exclusive_claim")
    @AfterBatch(batch = "sable_heavy_04_exclusive_claim")
    public static void afterHeavyExclusiveClaim(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_05_shared_alignment")
    @AfterBatch(batch = "sable_heavy_05_shared_alignment")
    public static void afterHeavySharedAlignment(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_06_reject_misaligned")
    @AfterBatch(batch = "sable_heavy_06_reject_misaligned")
    public static void afterHeavyMisalignmentRejection(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_08_destroy_release")
    @AfterBatch(batch = "sable_heavy_08_destroy_release")
    public static void afterHeavyDestroyRelease(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_09_reload_restore")
    @AfterBatch(batch = "sable_heavy_09_reload_restore")
    public static void afterHeavyReloadRestore(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_10_lazy_invalidation")
    @AfterBatch(batch = "sable_heavy_10_lazy_invalidation")
    public static void afterHeavyLazyInvalidation(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_mass_trim")
    @AfterBatch(batch = "sable_mass_trim")
    public static void afterMassTrim(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_11_part_removal")
    @AfterBatch(batch = "sable_heavy_11_part_removal")
    public static void afterHeavyPartRemoval(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_heavy_12_core_removal")
    @AfterBatch(batch = "sable_heavy_12_core_removal")
    public static void afterHeavyCoreRemoval(ServerLevel level) {
        removeAllSubLevels(level);
    }

    private static void removeAllSubLevels(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        List<SubLevel> fixtures = List.copyOf(container.getAllSubLevels());
        for (SubLevel fixture : fixtures) {
            container.removeSubLevel(fixture, SubLevelRemovalReason.REMOVED);
        }
        container.processSubLevelRemovals();
        if (!container.getAllSubLevels().isEmpty()) {
            throw new IllegalStateException("Sable GameTest fixture cleanup left "
                + container.getAllSubLevels().size() + " sub-level(s) loaded");
        }
    }
}
