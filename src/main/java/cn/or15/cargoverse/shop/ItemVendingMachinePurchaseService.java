package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
import cn.or15.cargoverse.trade.ItemVendingMachineTransaction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Stable server entry point for the large item vending machine. */
public final class ItemVendingMachinePurchaseService {
    private ItemVendingMachinePurchaseService() {
    }

    public static Result purchase(ServerPlayer player,
                                  ItemVendingMachineBlockEntity machine) {
        return ItemVendingMachineTransaction.purchase(player, machine);
    }

    public static long roundedPrice(double unitPrice, int quantity) {
        return roundedPrice(unitPrice, quantity, 1.0D);
    }

    public static long roundedPrice(double unitPrice, int quantity,
                                    double priceModifier) {
        double total = unitPrice * quantity * priceModifier;
        if (!Double.isFinite(total) || total < 0.0D
            || total > Long.MAX_VALUE) return -1L;
        return Math.round(total);
    }

    public record Result(boolean success, Component message) {
        public static Result success(Component message) {
            return new Result(true, message);
        }

        public static Result failure(Component message) {
            return new Result(false, message);
        }
    }
}
