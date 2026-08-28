package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.shop.ShopDefinition;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointPricingService;
import net.minecraft.server.level.ServerLevel;

/** Price and available-purchase calculations for shop commodities. */
final class ShopTerminalPricing {
    int availablePurchases(ServerLevel level, String tradePointId, ShopTerminalCatalog catalog,
                           int commodityIndex, ShopDefinition definition, boolean tradePointBound) {
        if (level == null || !tradePointBound || definition == null || commodityIndex < 0
            || commodityIndex >= definition.commodities().size()) return 0;
        ShopDefinition.Commodity commodity = definition.commodities().get(commodityIndex);
        if (!catalog.contains(commodity.id())) return 0;
        double availableUnits = TradePointInventoryService.outputUnits(level, tradePointId, commodity.cargoGood());
        return (int) Math.min(Integer.MAX_VALUE,
            Math.floor(Math.max(0.0D, availableUnits) / Math.max(1, commodity.cargoUnits())));
    }

    int resolvedPrice(ServerLevel level, String tradePointId, int commodityIndex, ShopDefinition definition) {
        if (definition == null || commodityIndex < 0 || commodityIndex >= definition.commodities().size()) return 0;
        ShopDefinition.Commodity commodity = definition.commodities().get(commodityIndex);
        if (level == null) return commodity.price();
        double modifier = TradePointPricingService.shopPriceModifier(level, tradePointId, commodity.cargoGood());
        return Math.max(0, (int) Math.round(commodity.price() * modifier));
    }

    static boolean isProsperityUnlocked(ShopDefinition.Commodity commodity, double prosperity) {
        return commodity != null && prosperity >= commodity.requiredProsperity();
    }
}
