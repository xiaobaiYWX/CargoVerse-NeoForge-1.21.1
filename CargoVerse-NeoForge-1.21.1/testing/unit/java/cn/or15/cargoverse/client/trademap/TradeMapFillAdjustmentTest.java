package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapFillAdjustmentTest {
    private static final int PARCHMENT = 0xFFC59E6D;

    @Test
    void leavesUnexploredParchmentUnmodified() {
        assertEquals(PARCHMENT,
            TradeMapFillAdjustment.forRegion(TradeMapFillRegion.UNEXPLORED)
                .apply(PARCHMENT));
    }

    @Test
    void leavesWaterParchmentUnmodified() {
        assertEquals(PARCHMENT,
            TradeMapFillAdjustment.forRegion(TradeMapFillRegion.WATER)
                .apply(PARCHMENT));
    }

    @Test
    void keepsTheRemainingRegionTreatmentsDistinctAndOpaque() {
        Set<Integer> colors = new HashSet<>();
        for (TradeMapFillRegion region : TradeMapFillRegion.values()) {
            int adjusted = TradeMapFillAdjustment.forRegion(region).apply(PARCHMENT);
            assertEquals(0xFF, adjusted >>> 24);
            colors.add(adjusted);
        }

        assertEquals(TradeMapFillRegion.values().length - 1, colors.size());
        int voidColor = TradeMapFillAdjustment.forRegion(TradeMapFillRegion.VOID)
            .apply(PARCHMENT);
        int landColor = TradeMapFillAdjustment.forRegion(TradeMapFillRegion.LAND)
            .apply(PARCHMENT);
        assertTrue(brightness(voidColor) < brightness(landColor));
    }

    @Test
    void usesTheDedicatedTextureOnlyForUnexploredRegions() {
        int exploredBase = 0xFFCC8844;
        int unexploredBase = 0xFFEEDDBB;
        TradeMapFillMaterials.Snapshot snapshot = new TradeMapFillMaterials.Snapshot(
            TradeMapFillMaterial.solid(exploredBase),
            TradeMapFillMaterial.solid(unexploredBase), 7L);

        assertEquals(unexploredBase,
            snapshot.sampleArgb(TradeMapFillRegion.UNEXPLORED, 0, 0));
        assertEquals(exploredBase,
            snapshot.sampleArgb(TradeMapFillRegion.WATER, 0, 0));
        assertEquals(TradeMapFillAdjustment.forRegion(TradeMapFillRegion.LAND)
                .apply(exploredBase),
            snapshot.sampleArgb(TradeMapFillRegion.LAND, 0, 0));
    }

    private static int brightness(int argb) {
        return (argb >>> 16 & 0xFF) + (argb >>> 8 & 0xFF) + (argb & 0xFF);
    }
}
