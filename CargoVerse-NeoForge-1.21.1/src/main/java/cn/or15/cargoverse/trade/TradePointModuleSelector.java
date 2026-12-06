package cn.or15.cargoverse.trade;


import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Deterministically draws one definition for every configured trade-point module. */
final class TradePointModuleSelector {
    private TradePointModuleSelector() {}

    static Map<String, TradePointModuleBinding> select(String tradePointId, TradePointDefinition definition) {
        Map<String, TradePointModuleBinding> selected = new LinkedHashMap<>();
        definition.modules().forEach((moduleId, module) -> {
            var candidate = selectCandidate(tradePointId, definition, moduleId, module);
            selected.put(moduleId, new TradePointModuleBinding(module.minProsperityLevel(), candidate.definition()));
        });
        return Map.copyOf(selected);
    }

    private static TradePointDefinition.DefinitionCandidate selectCandidate(String tradePointId,
        TradePointDefinition definition, String moduleId, TradePointDefinition.ModuleDefinition module) {
        long totalWeight = module.definitionsPool().stream().mapToLong(value -> value.weight()).sum();
        Random random = new Random(seed(tradePointId + "\0" + definition.id() + "\0" + moduleId));
        long roll = random.nextLong(totalWeight);
        for (var candidate : module.definitionsPool()) {
            if (candidate.weight() <= 0) continue;
            roll -= candidate.weight();
            if (roll < 0) return candidate;
        }
        throw new IllegalStateException("No selectable definition for module " + moduleId);
    }

    private static long seed(String value) {
        long hash = 0xcbf29ce484222325L;
        for (byte next : value.getBytes(StandardCharsets.UTF_8)) {
            hash ^= next & 0xffL;
            hash *= 0x100000001b3L;
        }
        return hash;
    }
}
