package cn.or15.cargoverse.trade.production;

import java.util.*;

/** Persisted drawn lines plus the five ordered slots that actually enable production. */
public record TradePointProductionLayout(List<ResolvedProductionLine> selectedLines,
                                         List<String> lineSlots) {
    public static final int SLOT_COUNT = 5;
    public static final TradePointProductionLayout EMPTY =
        new TradePointProductionLayout(List.of());

    /** Newly drawn layouts fill their first five lines into slots in draw order. */
    public TradePointProductionLayout(List<ResolvedProductionLine> selectedLines) {
        this(selectedLines, initialSlots(selectedLines));
    }

    public TradePointProductionLayout {
        selectedLines = List.copyOf(selectedLines);
        if (selectedLines.size() > 1024) {
            throw new IllegalArgumentException("Too many selected lines");
        }
        Set<String> ids = new LinkedHashSet<>(), inputs = new HashSet<>(), outputs = new HashSet<>();
        for (var line : selectedLines) {
            if (!ids.add(lineKey(line))) throw new IllegalArgumentException("Duplicate selected line");
            outputs.add(line.output().cargoGood().toString());
            line.inputs().forEach(input -> inputs.add(input.cargoGood().toString()));
        }
        if (!Collections.disjoint(inputs, outputs) || inputs.size() > 256 || outputs.size() > 256) {
            throw new IllegalArgumentException("Input/output overlap or too many inventory goods");
        }
        if (lineSlots == null || lineSlots.size() != SLOT_COUNT) {
            throw new IllegalArgumentException("Production layout requires exactly five slots");
        }
        List<String> normalizedSlots = new ArrayList<>(SLOT_COUNT);
        Set<String> slotted = new HashSet<>();
        for (String raw : lineSlots) {
            String key = raw == null ? "" : raw.trim();
            if (!key.isEmpty() && (!ids.contains(key) || !slotted.add(key))) {
                throw new IllegalArgumentException("Invalid or duplicate production-line slot: " + key);
            }
            normalizedSlots.add(key);
        }
        lineSlots = Collections.unmodifiableList(normalizedSlots);
    }

    public List<ResolvedProductionLine> activeLines() {
        Map<String, ResolvedProductionLine> indexed = new HashMap<>();
        selectedLines.forEach(line -> indexed.put(lineKey(line), line));
        return lineSlots.stream().filter(key -> !key.isEmpty())
            .map(indexed::get).filter(Objects::nonNull).toList();
    }

    public OptionalInt slotIndexOf(String lineKey) {
        int index = lineSlots.indexOf(lineKey == null ? "" : lineKey);
        return index < 0 ? OptionalInt.empty() : OptionalInt.of(index);
    }

    public TradePointProductionLayout withSlot(int slot, String lineKey) {
        if (slot < 0 || slot >= SLOT_COUNT) throw new IllegalArgumentException("Invalid production slot");
        List<String> changed = new ArrayList<>(lineSlots);
        changed.set(slot, lineKey == null ? "" : lineKey.trim());
        return new TradePointProductionLayout(selectedLines, changed);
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

    public static String lineKey(ResolvedProductionLine line) {
        return line.poolId() + "#" + line.lineId();
    }

    private static List<String> initialSlots(List<ResolvedProductionLine> lines) {
        List<String> slots = new ArrayList<>(Collections.nCopies(SLOT_COUNT, ""));
        if (lines == null) return slots;
        for (int index = 0; index < Math.min(SLOT_COUNT, lines.size()); index++) {
            slots.set(index, lineKey(lines.get(index)));
        }
        return slots;
    }
}
