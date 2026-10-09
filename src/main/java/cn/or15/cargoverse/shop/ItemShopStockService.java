package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointState;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;

/** Per-trade-point daily stock for item-shop offers. */
public final class ItemShopStockService {
    private ItemShopStockService() {
    }

    public static int remaining(TradePointState state,
                                ItemShopDefinition.Offer offer) {
        if (state == null || offer == null) return 0;
        return offer.stock().remaining(
            state.currentDayShopSales().getOrDefault(offer.id(), 0));
    }

    public static boolean canPurchase(TradePointState state,
                                      ItemShopDefinition.Offer offer,
                                      int quantity) {
        return quantity > 0 && remaining(state, offer) >= quantity;
    }

    public static Consumption consume(ServerLevel level, String tradePointId,
                                      ItemShopDefinition.Offer offer,
                                      int quantity) {
        if (level == null || offer == null || quantity <= 0) {
            return Consumption.failure();
        }
        TradePointState state = TradePointDayProcessor.recoveredState(level,
            tradePointId);
        if (!canPurchase(state, offer, quantity)) {
            return Consumption.failure();
        }
        if (offer.stock().unlimited()) {
            return Consumption.success(Receipt.EMPTY);
        }
        int oldSold = state.currentDayShopSales().getOrDefault(offer.id(), 0);
        if (oldSold > Integer.MAX_VALUE - quantity) {
            return Consumption.failure();
        }
        var sales = new LinkedHashMap<>(state.currentDayShopSales());
        sales.put(offer.id(), oldSold + quantity);
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return Consumption.failure();
        data.put(state.withCurrentDayShopSales(sales));
        return Consumption.success(new Receipt(data, state));
    }

    public record Consumption(boolean success, Receipt receipt) {
        private static Consumption success(Receipt receipt) {
            return new Consumption(true, receipt);
        }

        private static Consumption failure() {
            return new Consumption(false, Receipt.EMPTY);
        }
    }

    public static final class Receipt {
        private static final Receipt EMPTY = new Receipt(null, null);
        private final TradePointEconomySavedData data;
        private final TradePointState previous;
        private boolean closed;

        private Receipt(TradePointEconomySavedData data,
                        TradePointState previous) {
            this.data = data;
            this.previous = previous;
        }

        public void complete() {
            this.closed = true;
        }

        public void restore() {
            if (this.closed) return;
            this.closed = true;
            if (this.data != null && this.previous != null) {
                this.data.put(this.previous);
            }
        }
    }
}
