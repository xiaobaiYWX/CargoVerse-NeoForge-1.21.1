package cn.or15.cargoverse.trade.structure;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Function;

/** Pure planner for independent vertical foundation markers. */
public final class FoundationGridPlanner {
    public static final int MAX_DOWNWARD_SEARCH_DISTANCE = 32;

    private static final Comparator<Cell> CELL_ORDER = Comparator
        .comparingInt(Cell::y)
        .thenComparingInt(Cell::z)
        .thenComparingInt(Cell::x);

    private FoundationGridPlanner() {
    }

    public static Plan plan(Collection<Cell> markerCells,
                            Function<Cell, OptionalInt> groundProbe) {
        List<Cell> cells = markerCells.stream().distinct().sorted(CELL_ORDER).toList();
        List<NodePlan> nodes = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            OptionalInt floorY = groundProbe.apply(cell);
            SupportType type = floorY.isPresent()
                ? SupportType.PILLAR
                : SupportType.FLOATING;
            nodes.add(new NodePlan(cell, type, floorY));
        }
        return new Plan(List.copyOf(nodes));
    }

    public record Cell(int x, int y, int z) {
    }

    public record NodePlan(Cell cell, SupportType type, OptionalInt floorY) {
    }

    public record Plan(List<NodePlan> nodes) {
    }

    public enum SupportType {
        PILLAR,
        FLOATING
    }
}
