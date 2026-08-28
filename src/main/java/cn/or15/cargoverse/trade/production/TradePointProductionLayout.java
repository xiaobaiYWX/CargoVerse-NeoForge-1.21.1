package cn.or15.cargoverse.trade.production;

import java.util.*;

/** Persisted initialization result; selectors are never revisited during production or reload. */
public record TradePointProductionLayout(List<ResolvedProductionLine> selectedLines) {
    public static final TradePointProductionLayout EMPTY = new TradePointProductionLayout(List.of());
    public TradePointProductionLayout {
        selectedLines = List.copyOf(selectedLines);
        if (selectedLines.size() > 1024) throw new IllegalArgumentException("Too many selected lines");
        Set<String> ids = new HashSet<>(), inputs = new HashSet<>(), outputs = new HashSet<>();
        for (var line : selectedLines) {
            if (!ids.add(line.poolId() + "#" + line.lineId())) throw new IllegalArgumentException("Duplicate selected line");
            outputs.add(line.output().cargoGood().toString());
            line.inputs().forEach(input -> inputs.add(input.cargoGood().toString()));
        }
        if (!Collections.disjoint(inputs, outputs) || inputs.size() > 256 || outputs.size() > 256)
            throw new IllegalArgumentException("Input/output overlap or too many inventory goods");
    }
    public Set<String> inputGoods() {
        Set<String> out = new LinkedHashSet<>();
        selectedLines.forEach(line -> line.inputs().forEach(input -> out.add(input.cargoGood().toString())));
        return Collections.unmodifiableSet(out);
    }
    public Set<String> outputGoods() {
        Set<String> out = new LinkedHashSet<>();
        selectedLines.forEach(line -> out.add(line.output().cargoGood().toString()));
        return Collections.unmodifiableSet(out);
    }
}
