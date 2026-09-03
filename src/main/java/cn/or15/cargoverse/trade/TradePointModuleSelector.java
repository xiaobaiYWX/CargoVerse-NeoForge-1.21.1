package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.shop.ItemShopCatalogSelector;
import cn.or15.cargoverse.shop.ItemShopDefinition;
import cn.or15.cargoverse.shop.ItemShopRuntimeCatalog;
import cn.or15.cargoverse.trade.production.TradePointProductionResolver;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Deterministically draws one definition for every configured trade-point module. */
final class TradePointModuleSelector {
    private TradePointModuleSelector() {}

    static Map<String, TradePointModuleBinding> select(String tradePointId, TradePointDefinition definition) {
        var data = CargoDataReloadListener.INSTANCE.snapshot();
        List<CargoGoodDefinition> outputGoods = definition.modules()
            .containsKey(ItemShopRuntimeCatalog.MODULE_ID)
            ? TradePointProductionResolver.resolve(definition, data.cargo(),
                data.productionLinePools(), RandomSource.create(tradePointId.hashCode()))
                .outputGoods().stream().map(ResourceLocation::tryParse)
                .map(data.cargo()::good).flatMap(java.util.Optional::stream)
                .toList()
            : List.of();
        Map<String, TradePointModuleBinding> selected = new LinkedHashMap<>();
        definition.modules().forEach((moduleId, module) -> {
            var candidate = selectCandidate(tradePointId, definition, moduleId, module);
            List<String> selectedOffers = ItemShopRuntimeCatalog.MODULE_ID
                .equals(moduleId)
                ? selectItemShopOffers(tradePointId, candidate.definition(),
                    data.shopDefinitions().get(candidate.definition()), outputGoods)
                : List.of();
            selected.put(moduleId, new TradePointModuleBinding(
                module.minProsperityLevel(), candidate.definition(),
                selectedOffers));
        });
        return Map.copyOf(selected);
    }

    private static List<String> selectItemShopOffers(String tradePointId,
                                                      ResourceLocation id,
                                                      ItemShopDefinition shop,
                                                      List<CargoGoodDefinition> outputGoods) {
        if (shop == null) {
            throw new IllegalStateException("Missing selected item shop " + id);
        }
        return ItemShopCatalogSelector.select(tradePointId, id, shop,
            outputGoods);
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
