package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.*;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.TradePointDefinition;
import net.minecraft.util.RandomSource;
import java.util.*;

/** Bounded, transactional selection; failed candidates never reserve inventory slots. */
public final class TradePointProductionResolver {
    private TradePointProductionResolver() {}
    public static TradePointProductionLayout resolve(TradePointDefinition definition, CargoDataSet goods,
                                                     ProductionLinePools pools, RandomSource random) {
        List<ResolvedProductionLine> selected = new ArrayList<>();
        List<CargoGoodDefinition> ordered = goods.goods().stream().sorted(Comparator.comparingInt(CargoGoodDefinition::techLevel)
            .thenComparingInt(CargoGoodDefinition::baseValue).thenComparingInt(good -> classRank(good.cargoClass()))
            .thenComparing(good -> good.id().toString())).toList();
        for (var ref : definition.productionPools()) {
            var pool = pools.get(ref.pool()).orElseThrow(() -> new IllegalArgumentException("Missing pool " + ref.pool()));
            if (ref.fixed()) {
                for (String id : ref.lineIds()) {
                    var layout = new TradePointProductionLayout(selected);
                    if (layout.inputGoods().size() >= definition.inventoryProfile().inputSlots().slotCount()
                        && layout.outputGoods().size() >= definition.inventoryProfile().outputSlots().slotCount()) break;
                    var line = pool.lines().stream().filter(value -> value.id().equals(id)).findFirst().orElseThrow();
                    var accepted = tryResolve(definition, pool, line, selected, ordered);
                    if (accepted != null) selected.add(accepted);
                }
            } else for (int draw = 0; draw < ref.drawCount(); draw++) {
                var layout = new TradePointProductionLayout(selected);
                boolean outputFull = layout.outputGoods().size() >= definition.inventoryProfile().outputSlots().slotCount();
                boolean inputFull = layout.inputGoods().size() >= definition.inventoryProfile().inputSlots().slotCount();
                if (outputFull && inputFull) break;
                List<Weighted> eligible = new ArrayList<>();
                for (var line : pool.lines()) {
                    if (line.weight() <= 0 || outputFull != layout.outputGoods().contains(line.output().cargoGood().toString())) continue;
                    var result = tryResolve(definition, pool, line, selected, ordered);
                    if (result != null) eligible.add(new Weighted(result,line.weight()));
                }
                if (eligible.isEmpty()) break;
                double max = eligible.stream().mapToDouble(Weighted::weight).max().orElseThrow();
                double ticket = random.nextDouble() * eligible.stream().mapToDouble(value -> value.weight()/max).sum();
                Weighted chosen = eligible.getLast();
                for (var candidate : eligible) { ticket -= candidate.weight()/max; if (ticket < 0) { chosen = candidate; break; } }
                selected.add(chosen.line());
            }
        }
        return new TradePointProductionLayout(selected);
    }
    private static ResolvedProductionLine tryResolve(TradePointDefinition config, ProductionLinePoolDefinition pool,
        ProductionLineDefinition line, List<ResolvedProductionLine> selected, List<CargoGoodDefinition> ordered) {
        if (selected.stream().anyMatch(value -> value.poolId().equals(pool.id()) && value.lineId().equals(line.id()))
            || config.initialProsperityLevel() < line.minProsperityLevel() || config.techLevel() < line.techLevel()) return null;
        var layout = new TradePointProductionLayout(selected);
        Set<String> inputs = new LinkedHashSet<>(layout.inputGoods()), outputs = layout.outputGoods();
        String output = line.output().cargoGood().toString();
        if (inputs.contains(output)) return null;
        List<ResolvedProductionLine.Input> bindings = new ArrayList<>();
        for (var input : line.inputs()) {
            var matches = ordered.stream().filter(input.selector()::matches)
                .filter(good -> !outputs.contains(good.id().toString()) && !output.equals(good.id().toString())).toList();
            var chosen = matches.stream().filter(good -> inputs.contains(good.id().toString())).findFirst().orElse(null);
            if (chosen == null) {
                if (inputs.size() >= config.inventoryProfile().inputSlots().slotCount() || matches.isEmpty()) return null;
                chosen = matches.getFirst(); inputs.add(chosen.id().toString());
            }
            bindings.add(new ResolvedProductionLine.Input(chosen.id(), input.consumptionRate(), line.output().amount()*input.consumptionRate()));
        }
        if (!outputs.contains(output) && outputs.size() >= config.inventoryProfile().outputSlots().slotCount()) return null;
        return new ResolvedProductionLine(pool.id(),line.id(),line.displayName(),line.output(),bindings);
    }
    private static int classRank(CargoClass type) {
        return switch(type) { case NONE -> 4; case ANOMALOUS_CARGO -> 3; case SPECIAL_RESOURCE, RESEARCH_SAMPLE -> 2; case HAZARDOUS_MATERIAL -> 1; default -> 0; };
    }
    private record Weighted(ResolvedProductionLine line,double weight) {}
}
