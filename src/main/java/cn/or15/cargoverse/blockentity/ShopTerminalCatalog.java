package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.shop.ShopDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/** Trade-point binding and stable, progressively unlocked commodity catalog. */
final class ShopTerminalCatalog {
    private String shopDefinitionId = "";
    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
    private int appliedListCapacity = -1;
    private final List<String> visibleCommodityIds = new ArrayList<>();

    void setShopDefinitionId(String shopDefinitionId) {
        this.shopDefinitionId = normalize(shopDefinitionId, 256);
        clearVisible();
    }

    boolean bindGenerated(String tradePointId, String tradePointDefinitionId, BlockPos position) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || (normalized.equals(this.tradePointId) && !this.shopDefinitionId.isBlank())) {
            return false;
        }
        this.tradePointId = normalized;
        this.cachedTradePointDefinitionId = normalize(tradePointDefinitionId, 256);
        selectShopDefinition(position);
        clearVisible();
        return true;
    }

    void setTradePointId(String tradePointId) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
    }

    boolean updateCachedTradePointDefinition(String definitionId) {
        String normalized = normalize(definitionId, 256);
        if (normalized.equals(this.cachedTradePointDefinitionId)) return false;
        this.cachedTradePointDefinitionId = normalized;
        return true;
    }

    void selectShopDefinition(BlockPos position) {
        if (this.cachedTradePointDefinitionId.isBlank()) {
            this.shopDefinitionId = "";
            return;
        }
        long seed = position.asLong();
        seed = seed * 31L + this.tradePointId.hashCode();
        seed = seed * 31L + this.cachedTradePointDefinitionId.hashCode();
        this.shopDefinitionId = normalize(TradePointDefinitionReloadListener.INSTANCE
            .get(this.cachedTradePointDefinitionId).selectShopDefinition(seed), 256);
    }

    boolean synchronize(ShopDefinition definition, boolean tradePointBound, double prosperity,
                        int currentCapacity, BlockPos position) {
        if (!tradePointBound || definition == null || definition.commodities().isEmpty()) return false;
        Set<String> validIds = definition.commodities().stream()
            .map(ShopDefinition.Commodity::id).collect(Collectors.toSet());
        boolean changed = this.visibleCommodityIds.removeIf(id -> !validIds.contains(id));
        if (this.appliedListCapacity >= 0 && currentCapacity <= this.appliedListCapacity) return changed;

        List<Integer> candidates = new ArrayList<>();
        for (int index = 0; index < definition.commodities().size(); index++) {
            ShopDefinition.Commodity commodity = definition.commodities().get(index);
            if (ShopTerminalPricing.isProsperityUnlocked(commodity, prosperity)
                && !this.visibleCommodityIds.contains(commodity.id())) {
                candidates.add(index);
            }
        }
        int count = Math.min(currentCapacity, this.visibleCommodityIds.size() + candidates.size());
        Random random = new Random(growthSeed(position, definition, this.visibleCommodityIds.size()));
        while (this.visibleCommodityIds.size() < count && !candidates.isEmpty()) {
            int selected = pickWeightedCandidate(definition, candidates, random);
            this.visibleCommodityIds.add(definition.commodities().get(candidates.remove(selected)).id());
            changed = true;
        }
        this.appliedListCapacity = currentCapacity;
        return true;
    }

    boolean clearVisible() {
        boolean changed = !this.visibleCommodityIds.isEmpty() || this.appliedListCapacity != -1;
        this.visibleCommodityIds.clear();
        this.appliedListCapacity = -1;
        return changed;
    }

    boolean contains(String commodityId) { return this.visibleCommodityIds.contains(commodityId); }
    List<String> visibleCommodityIds() { return List.copyOf(this.visibleCommodityIds); }
    String shopDefinitionId() { return this.shopDefinitionId; }
    String tradePointId() { return this.tradePointId; }
    String cachedTradePointDefinitionId() { return this.cachedTradePointDefinitionId; }
    int appliedListCapacity() { return this.appliedListCapacity; }

    void load(ShopTerminalPersistence.State state) {
        this.shopDefinitionId = state.shopDefinitionId();
        this.tradePointId = state.tradePointId();
        this.cachedTradePointDefinitionId = state.cachedTradePointDefinitionId();
        this.appliedListCapacity = state.appliedListCapacity();
        this.visibleCommodityIds.clear();
        this.visibleCommodityIds.addAll(state.visibleCommodityIds());
    }

    private long growthSeed(BlockPos position, ShopDefinition definition, int existingCount) {
        long seed = position.asLong();
        seed = seed * 31L + this.tradePointId.hashCode();
        seed = seed * 31L + definition.id().hashCode();
        return seed * 31L + existingCount;
    }

    private static int pickWeightedCandidate(ShopDefinition definition, List<Integer> candidates, Random random) {
        int totalWeight = candidates.stream().mapToInt(index -> appearanceTickets(
            definition.commodities().get(index).weight())).sum();
        int roll = random.nextInt(Math.max(1, totalWeight));
        for (int candidate = 0; candidate < candidates.size(); candidate++) {
            roll -= appearanceTickets(definition.commodities().get(candidates.get(candidate)).weight());
            if (roll < 0) return candidate;
        }
        return candidates.size() - 1;
    }

    private static int appearanceTickets(int weight) { return Math.max(1, 1000 / Math.max(1, weight)); }
    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}
