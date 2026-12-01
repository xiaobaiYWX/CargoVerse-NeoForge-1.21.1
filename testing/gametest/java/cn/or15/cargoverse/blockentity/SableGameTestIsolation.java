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

    @BeforeBatch(batch = "sable_ordinary_matched_timeout")
    @AfterBatch(batch = "sable_ordinary_matched_timeout")
    public static void afterOrdinaryMatchedTimeout(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_mass_trim")
    @AfterBatch(batch = "sable_mass_trim")
    public static void afterMassTrim(ServerLevel level) {
        removeAllSubLevels(level);
    }

    @BeforeBatch(batch = "sable_mass_trim_assembly")
    @AfterBatch(batch = "sable_mass_trim_assembly")
    public static void afterMassTrimAssembly(ServerLevel level) {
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
