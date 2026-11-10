package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TradeMapMarkerSpatialIndexTest {
    @Test
    void returnsOnlyMarkersWhoseBoundsIntersectTheQuery() {
        TradeMapMarkerSpatialIndex index = new TradeMapMarkerSpatialIndex();
        index.upsert("point", new BlockPos(32, 70, 48));
        index.upsert("range", 240, 240, 520, 520);
        index.upsert("remote", new BlockPos(2_000, 70, 2_000));

        assertEquals(List.of("point", "range"),
            index.idsInside(0, 0, 256, 256));
        assertEquals(List.of("range"),
            index.idsInside(500, 500, 600, 600));
    }

    @Test
    void movingAndRemovingMarkersUpdatesEveryCoveredCell() {
        TradeMapMarkerSpatialIndex index = new TradeMapMarkerSpatialIndex();
        index.upsert("moving", 0, 0, 600, 600);
        assertEquals(List.of("moving"),
            index.idsInside(500, 500, 520, 520));

        index.upsert("moving", new BlockPos(-400, 64, -400));
        assertEquals(List.of(), index.idsInside(500, 500, 520, 520));
        assertEquals(List.of("moving"),
            index.idsInside(-450, -450, -350, -350));

        index.remove("moving");
        assertEquals(List.of(), index.idsInside(-450, -450, -350, -350));
    }

    @Test
    void oversizedBoundsUseTheBoundedFallbackWithoutLosingQueries() {
        TradeMapMarkerSpatialIndex index = new TradeMapMarkerSpatialIndex();
        index.upsert("continent", -1_000_000, -1_000_000,
            1_000_000, 1_000_000);

        assertEquals(List.of("continent"),
            index.idsInside(30_000, -20_000, 31_000, -19_000));
        index.clear();
        assertEquals(List.of(),
            index.idsInside(30_000, -20_000, 31_000, -19_000));
    }
}
