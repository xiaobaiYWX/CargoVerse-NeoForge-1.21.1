package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Deterministically draws one trade point's persistent item-shop catalog. */
public final class ItemShopCatalogSelector {
    private ItemShopCatalogSelector() {
    }

    public static List<String> select(String tradePointId,
                                      ResourceLocation definitionId,
                                      ItemShopDefinition definition,
                                      List<CargoGoodDefinition> outputGoods) {
        List<ItemShopDefinition.Offer> eligible = definition.offers().stream()
            .filter(offer -> offer.weight() > 0.0D)
            .filter(offer -> offer.isEligibleForOutputs(outputGoods))
            .toList();
        if (eligible.isEmpty() || definition.catalog().drawCount() == 0) {
            return List.of();
        }
        Random random = new Random(seed(tradePointId + "\0" + definitionId));
        List<ItemShopDefinition.Offer> candidates = new ArrayList<>(eligible);
        List<String> selected = new ArrayList<>();
        int drawCount = definition.catalog().allowDuplicates()
            ? definition.catalog().drawCount()
            : Math.min(definition.catalog().drawCount(), candidates.size());
        for (int draw = 0; draw < drawCount; draw++) {
            ItemShopDefinition.Offer chosen = pick(candidates, random);
            selected.add(chosen.id());
            if (!definition.catalog().allowDuplicates()) {
                candidates.remove(chosen);
            }
        }
        return List.copyOf(selected);
    }

    private static ItemShopDefinition.Offer pick(
        List<ItemShopDefinition.Offer> candidates, Random random) {
        double max = candidates.stream().mapToDouble(
            ItemShopDefinition.Offer::weight).max().orElseThrow();
        double ticket = random.nextDouble() * candidates.stream()
            .mapToDouble(candidate -> candidate.weight() / max).sum();
        ItemShopDefinition.Offer chosen = candidates.getLast();
        for (ItemShopDefinition.Offer candidate : candidates) {
            ticket -= candidate.weight() / max;
            if (ticket < 0.0D) {
                chosen = candidate;
                break;
            }
        }
        return chosen;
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
