package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Compiled against the same goods snapshot with which it is atomically published. */
public final class ProductionLinePools {
    public static final ProductionLinePools EMPTY = new ProductionLinePools(Map.of(), Map.of());
    public static final int MAX_POOLS = 4096;
    private final Map<ResourceLocation, ProductionLinePoolDefinition> definitions;
    private final Map<ResourceLocation, List<CompiledLine>> compiled;

    private ProductionLinePools(Map<ResourceLocation, ProductionLinePoolDefinition> definitions,
                                Map<ResourceLocation, List<CompiledLine>> compiled) {
        this.definitions = Map.copyOf(definitions);
        this.compiled = Map.copyOf(compiled);
    }

    public static ProductionLinePools fromJson(Map<ResourceLocation, JsonElement> pools, CargoDataSet goods) {
        if (pools.size() > MAX_POOLS) throw new IllegalArgumentException("Too many production line pools");
        Map<ResourceLocation, ProductionLinePoolDefinition> definitions = new LinkedHashMap<>();
        Map<ResourceLocation, List<CompiledLine>> compiled = new LinkedHashMap<>();
        List<CargoGoodDefinition> candidates = goods.goods().stream()
            .sorted(Comparator.comparing(good -> good.id().toString())).toList();
        for (var entry : pools.entrySet()) {
            var pool = ProductionLinePoolDefinition.fromJson(entry.getKey(),
                ProductionLineDefinition.object(entry.getValue(), "pool " + entry.getKey()));
            List<CompiledLine> lines = new ArrayList<>();
            for (var line : pool.lines()) {
                if (goods.good(line.output().cargoGood()).isEmpty()) {
                    throw new IllegalArgumentException("Unknown output cargo good " + line.output().cargoGood()
                        + " in production pool " + pool.id() + " line " + line.id());
                }
                List<List<ResourceLocation>> inputs = line.inputs().stream().map(input -> candidates.stream()
                    .filter(input.selector()::matches).map(CargoGoodDefinition::id).toList()).toList();
                lines.add(new CompiledLine(line, inputs));
            }
            definitions.put(pool.id(), pool);
            compiled.put(pool.id(), List.copyOf(lines));
        }
        return new ProductionLinePools(definitions, compiled);
    }

    public Collection<ProductionLinePoolDefinition> all() { return definitions.values(); }

    public Optional<ProductionLinePoolDefinition> get(ResourceLocation poolId) { return Optional.ofNullable(definitions.get(poolId)); }

    /** Returns no result if the pool is absent or no positive-weight, fully resolvable line is eligible. */
    public Optional<ResolvedProductionLine> draw(ResourceLocation poolId, int prosperityLevel, int techLevel, RandomSource random) {
        List<CompiledLine> eligible = compiled.getOrDefault(poolId, List.of()).stream()
            .filter(line -> line.definition.weight() > 0 && prosperityLevel >= line.definition.minProsperityLevel()
                && techLevel >= line.definition.techLevel() && line.inputs.stream().noneMatch(List::isEmpty)).toList();
        if (eligible.isEmpty()) return Optional.empty();
        // Normalize first so even very large valid weights cannot overflow their sum.
        double max = eligible.stream().mapToDouble(line -> line.definition.weight()).max().orElseThrow();
        double total = eligible.stream().mapToDouble(line -> line.definition.weight() / max).sum();
        double ticket = random.nextDouble() * total;
        CompiledLine selected = eligible.getLast();
        for (CompiledLine line : eligible) {
            ticket -= line.definition.weight() / max;
            if (ticket < 0) { selected = line; break; }
        }
        List<ResolvedProductionLine.Input> inputs = new ArrayList<>();
        for (int i = 0; i < selected.inputs.size(); i++) {
            List<ResourceLocation> choices = selected.inputs.get(i);
            double rate = selected.definition.inputs().get(i).consumptionRate();
            inputs.add(new ResolvedProductionLine.Input(choices.get(random.nextInt(choices.size())),
                rate, selected.definition.output().amount() * rate));
        }
        var line = selected.definition;
        return Optional.of(new ResolvedProductionLine(poolId, line.id(), line.displayName(), line.output(), inputs));
    }

    private record CompiledLine(ProductionLineDefinition definition, List<List<ResourceLocation>> inputs) {}
}
