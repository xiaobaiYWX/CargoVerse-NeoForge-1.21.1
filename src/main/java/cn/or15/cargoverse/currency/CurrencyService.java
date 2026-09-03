package cn.or15.cargoverse.currency;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CurrencyService {
    public static final String DEFAULT_CURRENCY_ID = "cargoverse:enderite";

    private CurrencyService() {
    }

    public static boolean isValid(String currencyId) {
        return resolve(currencyId) != null;
    }

    public static long availableValue(Player player, String currencyId) {
        ResolvedCurrency currency = resolve(currencyId);
        if (player == null || currency == null) return 0L;
        long total = 0L;
        for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
            Item item = resolveItem(denomination.item());
            long count = countItem(player, item);
            try {
                total = Math.addExact(total, Math.multiplyExact(count, denomination.value()));
            } catch (ArithmeticException ignored) {
                return Long.MAX_VALUE;
            }
        }
        return total;
    }

    public static PaymentResult take(ServerPlayer player, String currencyId, long amount) {
        if (amount <= 0L) return PaymentResult.success(PaymentReceipt.EMPTY);
        ResolvedCurrency currency = resolve(currencyId);
        if (player == null || currency == null) return PaymentResult.invalid();
        if (availableValue(player, currencyId) < amount) return PaymentResult.insufficient();

        Map<Item, Long> available = new LinkedHashMap<>();
        for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
            Item item = resolveItem(denomination.item());
            if (item == null) return PaymentResult.invalid();
            available.put(item, countItem(player, item));
        }

        Map<Item, Long> removal = new LinkedHashMap<>();
        long remaining = amount;
        long removedValue = 0L;
        CurrencyDefinition.Denomination smallestSingleOverpay = null;
        for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
            Item item = resolveItem(denomination.item());
            if (available.getOrDefault(item, 0L) > 0L && denomination.value() >= amount
                && (smallestSingleOverpay == null || denomination.value() < smallestSingleOverpay.value())) {
                smallestSingleOverpay = denomination;
            }
        }
        for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
            Item item = resolveItem(denomination.item());
            long count = Math.min(available.getOrDefault(item, 0L), remaining / denomination.value());
            if (count <= 0L) continue;
            removal.put(item, count);
            available.put(item, available.get(item) - count);
            remaining -= count * denomination.value();
            removedValue += count * denomination.value();
        }
        if (remaining > 0L) {
            CurrencyDefinition.Denomination breaker = null;
            for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
                Item item = resolveItem(denomination.item());
                if (available.getOrDefault(item, 0L) > 0L && denomination.value() >= remaining
                    && (breaker == null || denomination.value() < breaker.value())) {
                    breaker = denomination;
                }
            }
            if (breaker == null) return PaymentResult.insufficient();
            Item item = resolveItem(breaker.item());
            removal.merge(item, 1L, Long::sum);
            removedValue += breaker.value();
        }
        if (smallestSingleOverpay != null && smallestSingleOverpay.value() < removedValue) {
            removal.clear();
            removal.put(resolveItem(smallestSingleOverpay.item()), 1L);
            removedValue = smallestSingleOverpay.value();
        }

        List<ItemStack> removed = new ArrayList<>();
        removal.forEach((item, count) -> removeItem(player, item, count, removed));
        long change = removedValue - amount;
        return PaymentResult.success(new PaymentReceipt(player, currency, removed, change));
    }

    public static boolean give(ServerPlayer player, String currencyId, long amount) {
        CreditResult result = credit(player, currencyId, amount);
        if (!result.success()) return false;
        result.receipt().complete();
        return true;
    }

    /** Gives currency immediately while retaining an exact synchronous rollback receipt. */
    public static CreditResult credit(ServerPlayer player, String currencyId, long amount) {
        ResolvedCurrency currency = resolve(currencyId);
        if (player == null || currency == null || amount < 0L) return CreditResult.failure();
        if (amount == 0L) return CreditResult.success(CreditReceipt.EMPTY);
        InventorySnapshot before = InventorySnapshot.capture(player);
        List<ItemEntity> dropped = new ArrayList<>();
        try {
            giveValue(player, currency, amount, dropped);
            return CreditResult.success(new CreditReceipt(player, before, dropped));
        } catch (RuntimeException exception) {
            before.restore(player);
            dropped.forEach(ItemEntity::discard);
            return CreditResult.failure();
        }
    }

    public static String displayName(String currencyId) {
        CurrencyDefinition group = CurrencyDefinitionReloadListener.INSTANCE.get(currencyId);
        if (group != null) return group.displayName();
        ResourceLocation displayItemId = displayItem(currencyId);
        Item item = resolveItem(displayItemId);
        return item == null ? currencyId : item.getDescription().getString();
    }

    private static ResourceLocation displayItem(String currencyId) {
        CurrencyDefinition group = CurrencyDefinitionReloadListener.INSTANCE.get(currencyId);
        if (group != null) return group.baseItem();
        ResourceLocation id = ResourceLocation.tryParse(currencyId == null ? "" : currencyId.trim());
        return resolveItem(id) == null ? null : id;
    }

    private static ResolvedCurrency resolve(String currencyId) {
        CurrencyDefinition group = CurrencyDefinitionReloadListener.INSTANCE.get(currencyId);
        if (group != null) return new ResolvedCurrency(group.displayName(), group.denominations());
        ResourceLocation id = ResourceLocation.tryParse(currencyId == null ? "" : currencyId.trim());
        Item item = resolveItem(id);
        if (item == null) return null;
        return new ResolvedCurrency(item.getDescription().getString(), List.of(new CurrencyDefinition.Denomination(id, 1L)));
    }

    private static Item resolveItem(ResourceLocation id) {
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? null : item;
    }

    private static long countItem(Player player, Item item) {
        if (item == null) return 0L;
        long total = 0L;
        for (ItemStack stack : player.getInventory().items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : player.getInventory().offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    private static void removeItem(ServerPlayer player, Item item, long count, List<ItemStack> removed) {
        long remaining = removeFrom(player.getInventory().items, item, count, removed);
        if (remaining > 0L) removeFrom(player.getInventory().offhand, item, remaining, removed);
    }

    private static long removeFrom(List<ItemStack> stacks, Item item, long remaining, List<ItemStack> removed) {
        for (ItemStack stack : stacks) {
            if (remaining <= 0L) break;
            if (stack.isEmpty() || !stack.is(item)) continue;
            int taken = (int) Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            removed.add(new ItemStack(item, taken));
            remaining -= taken;
        }
        return remaining;
    }

    private static void giveValue(ServerPlayer player, ResolvedCurrency currency, long amount) {
        giveValue(player, currency, amount, null);
    }

    private static void giveValue(ServerPlayer player, ResolvedCurrency currency,
                                  long amount, List<ItemEntity> dropped) {
        long remaining = amount;
        for (CurrencyDefinition.Denomination denomination : currency.denominations()) {
            long count = remaining / denomination.value();
            remaining %= denomination.value();
            giveItems(player, resolveItem(denomination.item()), count, dropped);
        }
    }

    private static void giveItems(ServerPlayer player, Item item, long count,
                                  List<ItemEntity> dropped) {
        if (item == null) return;
        long remaining = count;
        int maxStackSize = new ItemStack(item).getMaxStackSize();
        while (remaining > 0L) {
            int size = (int) Math.min(remaining, maxStackSize);
            ItemStack stack = new ItemStack(item, size);
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                ItemEntity entity = player.drop(stack, false);
                if (dropped != null && entity != null) dropped.add(entity);
            }
            remaining -= size;
        }
    }

    private record InventorySnapshot(List<ItemStack> items,
                                     List<ItemStack> armor,
                                     List<ItemStack> offhand) {
        static InventorySnapshot capture(ServerPlayer player) {
            return new InventorySnapshot(copy(player.getInventory().items),
                copy(player.getInventory().armor), copy(player.getInventory().offhand));
        }

        void restore(ServerPlayer player) {
            restore(player.getInventory().items, this.items);
            restore(player.getInventory().armor, this.armor);
            restore(player.getInventory().offhand, this.offhand);
            player.getInventory().setChanged();
        }

        private static List<ItemStack> copy(List<ItemStack> stacks) {
            return stacks.stream().map(ItemStack::copy).toList();
        }

        private static void restore(List<ItemStack> target, List<ItemStack> source) {
            int size = Math.min(target.size(), source.size());
            for (int i = 0; i < size; i++) target.set(i, source.get(i).copy());
        }
    }

    private record ResolvedCurrency(String displayName, List<CurrencyDefinition.Denomination> denominations) {
    }

    public record PaymentResult(Status status, PaymentReceipt receipt) {
        public static PaymentResult success(PaymentReceipt receipt) { return new PaymentResult(Status.SUCCESS, receipt); }
        public static PaymentResult invalid() { return new PaymentResult(Status.INVALID_CURRENCY, PaymentReceipt.EMPTY); }
        public static PaymentResult insufficient() { return new PaymentResult(Status.INSUFFICIENT, PaymentReceipt.EMPTY); }
        public boolean success() { return status == Status.SUCCESS; }
    }

    public enum Status { SUCCESS, INVALID_CURRENCY, INSUFFICIENT }

    public record CreditResult(boolean success, CreditReceipt receipt) {
        public static CreditResult success(CreditReceipt receipt) {
            return new CreditResult(true, receipt);
        }

        public static CreditResult failure() {
            return new CreditResult(false, CreditReceipt.EMPTY);
        }
    }

    public static final class CreditReceipt {
        private static final CreditReceipt EMPTY = new CreditReceipt(null, null, List.of());
        private final ServerPlayer player;
        private final InventorySnapshot before;
        private final List<ItemEntity> dropped;
        private boolean closed;

        private CreditReceipt(ServerPlayer player, InventorySnapshot before,
                              List<ItemEntity> dropped) {
            this.player = player;
            this.before = before;
            this.dropped = List.copyOf(dropped);
        }

        public void complete() {
            this.closed = true;
        }

        public void refund() {
            if (this.closed) return;
            this.closed = true;
            if (this.player == null || this.before == null) return;
            this.before.restore(this.player);
            this.dropped.forEach(ItemEntity::discard);
        }
    }

    public static final class PaymentReceipt {
        private static final PaymentReceipt EMPTY = new PaymentReceipt(null, null, List.of(), 0L);
        private final ServerPlayer player;
        private final ResolvedCurrency currency;
        private final List<ItemStack> removed;
        private final long change;
        private boolean closed;

        private PaymentReceipt(ServerPlayer player, ResolvedCurrency currency, List<ItemStack> removed, long change) {
            this.player = player;
            this.currency = currency;
            this.removed = List.copyOf(removed);
            this.change = Math.max(0L, change);
        }

        public void complete() {
            if (closed) return;
            if (player == null || currency == null || change <= 0L) {
                closed = true;
                return;
            }
            InventorySnapshot before = InventorySnapshot.capture(player);
            List<ItemEntity> dropped = new ArrayList<>();
            try {
                giveValue(player, currency, change, dropped);
                closed = true;
            } catch (RuntimeException exception) {
                before.restore(player);
                dropped.forEach(ItemEntity::discard);
                throw exception;
            }
        }

        public void refund() {
            if (closed) return;
            closed = true;
            if (player == null) return;
            for (ItemStack stack : removed) {
                ItemStack copy = stack.copy();
                player.getInventory().add(copy);
                if (!copy.isEmpty()) player.drop(copy, false);
            }
        }
    }
}
