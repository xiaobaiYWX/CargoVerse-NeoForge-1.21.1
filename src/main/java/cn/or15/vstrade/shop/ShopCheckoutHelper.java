package cn.or15.vstrade.shop;

import cn.or15.vstrade.blockentity.ShopTerminalBlockEntity;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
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
        Map<Integer, Integer> quantities = normalizeCart(cartLines);
        if (quantities.isEmpty()) {
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.empty_cart"));
        }

        Set<Integer> visibleIndices = new HashSet<>(terminal.currentVisibleCommodityIndices(definition));
        String licenseLevel = CargoShippingLicense.progress(
            CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID())
        ).currentLevel();
        Map<Item, Long> paymentTotals = new LinkedHashMap<>();
        Map<String, Long> tradeValueByCargoType = new LinkedHashMap<>();
        Map<String, Long> unitsByCargoType = new LinkedHashMap<>();
        Map<String, Long> requiredCargoUnits = new LinkedHashMap<>();
        List<ItemStack> output = new ArrayList<>();

        for (Map.Entry<Integer, Integer> cartEntry : quantities.entrySet()) {
            int index = cartEntry.getKey();
            int units = cartEntry.getValue();
            if (index < 0 || index >= definition.commodities().size() || !visibleIndices.contains(index)) {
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
            Item currency = resolveItem(commodity.currencyId());
            if (commodity.price() > 0 && currency == null) {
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
                if (!boundedMerge(paymentTotals, currency, linePrice, MAX_TRANSACTION_VALUE)) return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }
            if (!boundedMerge(tradeValueByCargoType, commodity.cargoType(), linePrice, MAX_TRANSACTION_VALUE)
                || !boundedMerge(unitsByCargoType, commodity.cargoType(), units, MAX_OUTPUT_ITEMS)
                || !boundedMerge(requiredCargoUnits, commodity.cargoType(), lineCargoUnits, MAX_TRANSACTION_VALUE)) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.invalid_item"));
            }
            addOutputStacks(output, item, lineOutput);
        }

        for (Map.Entry<String, Long> requirement : requiredCargoUnits.entrySet()) {
            if (TradePointEconomyHelper.outputCargoUnits(player.serverLevel(), terminal.effectiveTradePointId(), requirement.getKey()) < requirement.getValue()) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.purchase_limit"));
            }
        }
        for (Map.Entry<Item, Long> payment : paymentTotals.entrySet()) {
            if (countItem(player.getInventory(), payment.getKey()) < payment.getValue()) {
                return Result.failure(Component.translatable("message.cargoverse.shop.checkout.not_enough_payment", payment.getKey().getDescription().getString() + " x" + payment.getValue()));
            }
        }

        if (!TradePointEconomyHelper.consumeOutputCargoUnits(
            player.serverLevel(),
            terminal.effectiveTradePointId(),
            requiredCargoUnits
        )) {
            return Result.failure(Component.translatable("message.cargoverse.shop.checkout.purchase_limit"));
        }
        for (Map.Entry<Item, Long> payment : paymentTotals.entrySet()) {
            removeItem(player.getInventory(), payment.getKey(), payment.getValue());
        }
        terminal.setPendingOutput(output);
        for (Map.Entry<String, Long> entry : tradeValueByCargoType.entrySet()) {
            TradePointEconomyHelper.recordShopSale(player.serverLevel(), terminal.effectiveTradePointId(), entry.getKey(), Math.toIntExact(entry.getValue()), Math.toIntExact(unitsByCargoType.getOrDefault(entry.getKey(), 0L)));
        }
        return Result.success(Component.translatable("message.cargoverse.shop.checkout.success"));
    }

    private static Map<Integer, Integer> normalizeCart(List<CartLine> cartLines) {
        Map<Integer, Integer> out = new LinkedHashMap<>();
        if (cartLines == null) {
            return out;
        }
        for (CartLine line : cartLines) {
            if (line == null || line.quantity() <= 0 || line.commodityIndex() < 0) {
                continue;
            }
            out.merge(line.commodityIndex(), Math.min(999, line.quantity()), Integer::sum);
        }
        return out;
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

    private static long countItem(Inventory inventory, Item item) {
        long total = 0L;
        for (ItemStack stack : inventory.items) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void removeItem(Inventory inventory, Item item, long count) {
        long remaining = count;
        remaining = removeFromList(inventory.items, item, remaining);
        if (remaining > 0) {
            removeFromList(inventory.offhand, item, remaining);
        }
    }

    private static long removeFromList(List<ItemStack> stacks, Item item, long remaining) {
        for (ItemStack stack : stacks) {
            if (remaining <= 0) {
                break;
            }
            if (!stack.is(item) || stack.isEmpty()) {
                continue;
            }
            int taken = (int) Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
        return remaining;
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

    public record CartLine(int commodityIndex, int quantity) {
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
