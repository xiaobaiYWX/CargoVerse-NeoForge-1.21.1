package cn.or15.cargoverse.trade.structure;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoundationGridPlannerTest {
    @Test
    void everyMarkerUsesOnlyItsOwnGroundProbe() {
        var grounded = cell(0, 10, 0);
        var floating = cell(1, 10, 0);
        var plan = FoundationGridPlanner.plan(Set.of(grounded, floating), cell ->
            cell.equals(grounded) ? OptionalInt.of(4) : OptionalInt.empty());

        assertEquals(FoundationGridPlanner.SupportType.PILLAR,
            node(plan, grounded).type());
        assertEquals(4, node(plan, grounded).floorY().orElseThrow());
        assertEquals(FoundationGridPlanner.SupportType.FLOATING,
            node(plan, floating).type());
        assertTrue(node(plan, floating).floorY().isEmpty());
    }

    @Test
    void duplicateMarkersArePlannedOnceInStableOrder() {
        var high = cell(0, 11, 0);
        var low = cell(0, 10, 0);
        var plan = FoundationGridPlanner.plan(
            java.util.List.of(high, low, high), cell -> OptionalInt.empty());

        assertEquals(java.util.List.of(low, high),
            plan.nodes().stream().map(FoundationGridPlanner.NodePlan::cell).toList());
    }

    @Test
    void downwardSearchLimitRemainsThirtyTwoBlocks() {
        assertEquals(32, FoundationGridPlanner.MAX_DOWNWARD_SEARCH_DISTANCE);
    }

    private static FoundationGridPlanner.NodePlan node(
        FoundationGridPlanner.Plan plan,
        FoundationGridPlanner.Cell cell
    ) {
        return plan.nodes().stream()
            .filter(node -> node.cell().equals(cell))
            .findFirst()
            .orElseThrow();
    }

    private static FoundationGridPlanner.Cell cell(int x, int y, int z) {
        return new FoundationGridPlanner.Cell(x, y, z);
    }
}
