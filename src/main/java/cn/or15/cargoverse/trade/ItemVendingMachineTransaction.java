package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.currency.CurrencyIds;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.TradeKind;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.shop.ItemShopDefinition;
import cn.or15.cargoverse.shop.ItemShopRuntimeCatalog;
import cn.or15.cargoverse.shop.ItemVendingMachinePurchaseService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static cn.or15.cargoverse.shop.ItemVendingMachinePurchaseService.Result;

/** Server-exclusive validation and compensated checkout for item vending. */
public final class ItemVendingMachineTransaction {
    private static final long MAX_ITEMS_PER_PURCHASE = 1_000_000L;

    private ItemVendingMachineTransaction() {
    }

    public static Result purchase(ServerPlayer player,
                                  ItemVendingMachineBlockEntity machine) {
        if (player == null || machine == null
            || !(player.level() instanceof ServerLevel level)
            || machine.getLevel() != level || machine.isRemoved()
            || !machine.isWorldUiStructureValid()) {
            return failure("message.cargoverse.item_vending_machine.invalid_item");
        }
        return CargoTradeSerialExecutor.execute(level,
            () -> execute(player, machine, level));
    }

    private static Result execute(ServerPlayer player,
                                  ItemVendingMachineBlockEntity machine,
                                  ServerLevel level) {
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return failure(
                "message.cargoverse.item_vending_machine.license_required");
        }
        String tradePointId = machine.tradePointId();
        if (tradePointId.isBlank()
            || !TradePointRegistrationService.isActive(level, tradePointId)) {
            return failure("message.cargoverse.trade_point.unbound");
        }

        TradePointState state = TradePointDayProcessor.recoveredState(level,
            tradePointId);
        var catalog = ItemShopRuntimeCatalog.resolve(level, tradePointId);
        var offers = catalog.visibleOffersAt(state.prosperityLevel());
        if (offers.isEmpty()) return failure(
            "message.cargoverse.item_vending_machine.definition_missing");
        int index = Math.min(machine.selectedOfferIndex(), offers.size() - 1);
        ItemShopDefinition.Offer offer = offers.get(index);
        int quantity = machine.purchaseQuantity();
        Item item = BuiltInRegistries.ITEM.get(offer.result().item());
        long itemCount = multiply(offer.result().count(), quantity,
            MAX_ITEMS_PER_PURCHASE);
        double manufacturerModifier = ManufacturerTradeService.signedBuyModifier(
            level, tradePointId, player.getUUID());
        long totalPrice = ItemVendingMachinePurchaseService.roundedPrice(
            offer.price(), quantity, manufacturerModifier);
        String currencyId = CurrencyIds.VOID_BYTE.toString();
        if (item == null || item == Items.AIR || itemCount < 0L
            || totalPrice < 0L || !CurrencyService.isValid(currencyId)) {
            return failure("message.cargoverse.item_vending_machine.invalid_item");
        }

        if (!TradePointShopStockService.canPurchase(state, offer, quantity)) {
            return failure(
            "message.cargoverse.item_vending_machine.purchase_limit");
        }
        if (CurrencyService.availableValue(player, currencyId) < totalPrice) {
            return Result.failure(Component.translatable(
                "message.cargoverse.item_vending_machine.not_enough_payment",
                CurrencyService.displayName(currencyId) + " x" + totalPrice));
        }

        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment = CurrencyService.take(player,
                currencyId, totalPrice);
            if (!payment.success()) return failure(
                "message.cargoverse.item_vending_machine.not_enough_payment");
            transaction.addCompensation("vending.payment_taken",
                payment.receipt()::refund);

            var stock = TradePointShopStockService.consume(level, tradePointId,
                offer, quantity);
            if (!stock.success()) return failure(
                "message.cargoverse.item_vending_machine.purchase_limit");
            transaction.addCompensation("vending.stock_consumed",
                stock.receipt()::restore);

            if (!machine.storePurchasedItems(item, itemCount)) {
                throw new IllegalStateException(
                    "Vending output storage rejected purchased items");
            }
            transaction.addCompensation("vending.output_stored",
                () -> machine.rollbackStoredItems(item, itemCount));

            TradePointEconomySavedData pointData =
                TradePointEconomySavedData.get(level);
            if (pointData == null) {
                throw new IllegalStateException(
                    "Trade point economy storage is unavailable");
            }
            TradePointState beforeAccounting =
                TradePointDayProcessor.recoveredState(level, tradePointId);
            transaction.apply("vending.trade_recorded",
                () -> TradePointTransactionService.recordShopSale(level,
                    tradePointId, totalPrice),
                () -> pointData.put(beforeAccounting));

            var career = PlayerCareerStatisticsSavedData.get(level);
            transaction.apply("vending.recent_trade",
                () -> CargoTradeCareerStatistics.record(level, career, player.getUUID(),
                    null, tradePointId, totalPrice, TradeKind.VENDING_PURCHASE, System.currentTimeMillis()),
                career.compensationFor(player.getUUID()));

            payment.receipt().complete();
            stock.receipt().complete();
            transaction.commit();
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error(
                "Failed to vend item {} at trade point {}",
                offer.result().item(), tradePointId, exception);
            return failure(
                "message.cargoverse.item_vending_machine.transaction_failed");
        }

        try {
            machine.refreshNow();
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.warn(
                "Vending purchase committed but display refresh failed at {}",
                machine.getBlockPos(), exception);
        }
        return Result.success(Component.translatable(
            "message.cargoverse.item_vending_machine.purchase_stored"));
    }

    private static long multiply(long left, long right, long maximum) {
        try {
            long result = Math.multiplyExact(left, right);
            return result >= 0L && result <= maximum ? result : -1L;
        } catch (ArithmeticException ignored) {
            return -1L;
        }
    }

    private static Result failure(String key) {
        return Result.failure(Component.translatable(key));
    }
}
