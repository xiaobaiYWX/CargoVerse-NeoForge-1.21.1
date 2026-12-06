package cn.or15.cargoverse.trade.structure;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FoundationFillPlannerTest {
    @Test
    void adjacentCellsWithTheSameMaterialBecomeOneSpan() {
        var spans = FoundationFillPlanner.compress(List.of(
            cell(4, 10, 7, "stone"),
            cell(2, 10, 7, "stone"),
            cell(3, 10, 7, "stone")));

        assertEquals(List.of(new FoundationFillPlanner.Span<>(2, 4, 10, 7, "stone")),
            spans);
        assertEquals(3, spans.getFirst().length());
    }

    @Test
    void gapsRowsHeightsAndMaterialsSplitSpans() {
        var spans = FoundationFillPlanner.compress(List.of(
            cell(0, 10, 0, "stone"),
            cell(2, 10, 0, "stone"),
            cell(3, 10, 0, "brick"),
            cell(0, 10, 1, "stone"),
            cell(0, 11, 1, "stone")));

        assertEquals(List.of(
            new FoundationFillPlanner.Span<>(0, 0, 10, 0, "stone"),
            new FoundationFillPlanner.Span<>(2, 2, 10, 0, "stone"),
            new FoundationFillPlanner.Span<>(3, 3, 10, 0, "brick"),
            new FoundationFillPlanner.Span<>(0, 0, 10, 1, "stone"),
            new FoundationFillPlanner.Span<>(0, 0, 11, 1, "stone")),
            spans);
    }

    @Test
    void duplicateCellsAreRemovedBeforeCompression() {
        var duplicate = cell(5, 20, 9, "stone");
        assertEquals(1, FoundationFillPlanner.compress(List.of(duplicate, duplicate))
            .getFirst().length());
    }

    private static FoundationFillPlanner.Cell<String> cell(
        int x, int y, int z, String material
    ) {
        return new FoundationFillPlanner.Cell<>(x, y, z, material);
    }
}
