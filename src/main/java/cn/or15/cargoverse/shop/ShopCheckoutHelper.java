package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointTransactionService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShopCheckoutHelper {
    private static final long MAX_TRANSACTION_VALUE = 1_000_000_000L;
    private static final long MAX_OUTPUT_ITEMS = 1_000_000L;
    private ShopCheckoutHelper() {
    }

    public static Result checkout(ServerPlayer player, ShopTerminalBlockEntity terminal, List<CartLine> cartLines) {
        if (terminal.hasPendingOutput()) {
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.output_blocked"));
        }
        if (!terminal.isTradePointBound()) {
            return Result.failure(Component.translatable("message.cargoverse.trade_point.unbound"));
        }
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(terminal.getShopDefinitionId());
        if (definition == null) {
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.definition_missing"));
        }
        Map<String, Integer> quantities = normalizeCart(cartLines);
        if (quantities.isEmpty()) {
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.empty_cart"));
        }

        Set<String> visibleIds = new HashSet<>(terminal.currentVisibleCommodityIds(definition));
        String licenseLevel = CargoShippingLicense.progress(
            CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID())
        ).currentLevel();
        Map<String, Long> paymentTotals = new LinkedHashMap<>();
        Map<String, Long> tradeValueByCargoGood = new LinkedHashMap<>();
        Map<String, Long> unitsByCargoGood = new LinkedHashMap<>();
        Map<String, Long> requiredCargoUnits = new LinkedHashMap<>();
        List<ItemStack> output = new ArrayList<>();

        for (Map.Entry<String, Integer> cartEntry : quantities.entrySet()) {
            String commodityId = cartEntry.getKey();
            int units = cartEntry.getValue();
            int index = commodityIndex(definition, commodityId);
            if (index < 0 || !visibleIds.contains(commodityId)) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }

            ShopDefinition.Commodity commodity = definition.commodities().get(index);
            if (!terminal.isProsperityUnlocked(commodity)) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.prosperity_locked"));
            }
            if (!CargoShippingLicense.canPurchase(licenseLevel, commodity.requiredLicense())) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.license_locked", commodity.requiredLicense(), licenseLevel));
            }
            Item item = resolveItem(commodity.itemId());
            if (item == null) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item_id", commodity.itemId()));
            }
            if (commodity.price() > 0 && !CurrencyService.isValid(commodity.currencyId())) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_currency", commodity.currencyId()));
            }
            int price = terminal.resolvedPrice(index, definition);
            long linePrice = boundedMultiply(price, units, MAX_TRANSACTION_VALUE);
            long lineOutput = boundedMultiply(commodity.count(), units, MAX_OUTPUT_ITEMS);
            long lineCargoUnits = boundedMultiply(commodity.cargoUnits(), units, MAX_TRANSACTION_VALUE);
            if (linePrice < 0L || lineOutput < 0L || lineCargoUnits < 0L) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }
            if (price > 0) {
                if (!boundedMerge(paymentTotals, commodity.currencyId(), linePrice, MAX_TRANSACTION_VALUE)) return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }
            if (!boundedMerge(tradeValueByCargoGood, commodity.cargoGood(), linePrice, MAX_TRANSACTION_VALUE)
                || !boundedMerge(unitsByCargoGood, commodity.cargoGood(), units, MAX_OUTPUT_ITEMS)
                || !boundedMerge(requiredCargoUnits, commodity.cargoGood(), lineCargoUnits, MAX_TRANSACTION_VALUE)) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }
            addOutputStacks(output, item, lineOutput);
        }

        for (Map.Entry<String, Long> requirement : requiredCargoUnits.entrySet()) {
            if (!TradePointInventoryService.hasOutputUnits(player.serverLevel(), terminal.effectiveTradePointId(), requirement.getKey(), Math.toIntExact(requirement.getValue()))) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.purchase_limit"));
            }
        }
        for (Map.Entry<String, Long> payment : paymentTotals.entrySet()) {
            if (CurrencyService.availableValue(player, payment.getKey()) < payment.getValue()) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.not_enough_payment", CurrencyService.displayName(payment.getKey()) + " x" + payment.getValue()));
            }
        }

        List<CurrencyService.PaymentReceipt> receipts = new ArrayList<>();
        for (Map.Entry<String, Long> payment : paymentTotals.entrySet()) {
            CurrencyService.PaymentResult result = CurrencyService.take(player, payment.getKey(), payment.getValue());
            if (!result.success()) {
                receipts.forEach(CurrencyService.PaymentReceipt::refund);
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.not_enough_payment", CurrencyService.displayName(payment.getKey()) + " x" + payment.getValue()));
            }
            receipts.add(result.receipt());
        }

        if (!TradePointInventoryService.consumeOutputUnits(
            player.serverLevel(),
            terminal.effectiveTradePointId(),
            requiredCargoUnits
        )) {
            receipts.forEach(CurrencyService.PaymentReceipt::refund);
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.purchase_limit"));
        }
        receipts.forEach(CurrencyService.PaymentReceipt::complete);
        terminal.setPendingOutput(output);
        for (Map.Entry<String, Long> entry : tradeValueByCargoGood.entrySet()) {
            TradePointTransactionService.recordShopSale(player.serverLevel(), terminal.effectiveTradePointId(), entry.getKey(), Math.toIntExact(entry.getValue()), Math.toIntExact(unitsByCargoGood.getOrDefault(entry.getKey(), 0L)));
        }
        return Result.success(Component.translatable("message.cargoverse.shop.checkout.success"));
    }

    private static Map<String, Integer> normalizeCart(List<CartLine> cartLines) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (cartLines == null) {
            return out;
        }
        for (CartLine line : cartLines) {
            if (line == null || line.quantity() <= 0 || line.commodityId() == null || line.commodityId().isBlank()) {
                continue;
            }
            out.merge(line.commodityId().trim(), Math.min(999, line.quantity()), Integer::sum);
        }
        return out;
    }

    private static int commodityIndex(ShopDefinition definition, String commodityId) {
        if (definition == null || commodityId == null) return -1;
        for (int i = 0; i < definition.commodities().size(); i++) {
            if (commodityId.equals(definition.commodities().get(i).id())) return i;
        }
        return -1;
    }

    private static Item resolveItem(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId == null ? "" : itemId.trim());
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == Items.AIR ? null : item;
    }

    private static void addOutputStacks(List<ItemStack> output, Item item, long count) {
        long remaining = Math.max(0L, count);
        while (remaining > 0) {
            int size = (int) Math.min(remaining, new ItemStack(item).getMaxStackSize());
            output.add(new ItemStack(item, size));
            remaining -= size;
        }
    }

    private static long boundedMultiply(long left, long right, long limit) {
        if (left < 0L || right < 0L) return -1L;
        try {
            long result = Math.multiplyExact(left, right);
            return result <= limit ? result : -1L;
        } catch (ArithmeticException ignored) {
            return -1L;
        }
    }

    private static <K> boolean boundedMerge(Map<K, Long> values, K key, long amount, long limit) {
        try {
            long result = Math.addExact(values.getOrDefault(key, 0L), amount);
            if (result > limit) return false;
            values.put(key, result);
            return true;
        } catch (ArithmeticException ignored) {
            return false;
        }
    }

    public record CartLine(String commodityId, int quantity) {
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
