package cn.or15.cargoverse.trade.structure;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Compresses an exact foundation footprint into horizontal scan-line spans. */
public final class FoundationFillPlanner {
    private FoundationFillPlanner() {
    }

    public static <T> List<Span<T>> compress(Collection<Cell<T>> cells) {
        List<Cell<T>> sorted = cells.stream()
            .distinct()
            .sorted(Comparator.comparingInt((Cell<T> cell) -> cell.y())
                .thenComparingInt(Cell::z)
                .thenComparingInt(Cell::x))
            .toList();
        if (sorted.isEmpty()) {
            return List.of();
        }

        java.util.ArrayList<Span<T>> spans = new java.util.ArrayList<>();
        Cell<T> first = sorted.getFirst();
        int startX = first.x();
        int endX = first.x();
        int y = first.y();
        int z = first.z();
        T value = first.value();
        for (int index = 1; index < sorted.size(); index++) {
            Cell<T> next = sorted.get(index);
            if (next.y() == y && next.z() == z && next.x() == endX + 1
                && Objects.equals(next.value(), value)) {
                endX = next.x();
                continue;
            }
            spans.add(new Span<>(startX, endX, y, z, value));
            startX = endX = next.x();
            y = next.y();
            z = next.z();
            value = next.value();
        }
        spans.add(new Span<>(startX, endX, y, z, value));
        return List.copyOf(spans);
    }

    public record Cell<T>(int x, int y, int z, T value) {
    }

    public record Span<T>(int minX, int maxX, int y, int z, T value) {
        public Span {
            if (maxX < minX) {
                throw new IllegalArgumentException("Foundation span ends before it starts");
            }
        }

        public int length() {
            return maxX - minX + 1;
        }
    }
}
