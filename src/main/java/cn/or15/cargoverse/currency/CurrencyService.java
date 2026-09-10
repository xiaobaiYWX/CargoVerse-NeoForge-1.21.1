package cn.or15.cargoverse.currency;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fixed Void Byte settlement backed by physical settlement-unit items carried
 * in the player's inventory. Void mixture and fluid containers are deliberately
 * outside the transaction boundary until phase-transposition is implemented.
 */
public final class CurrencyService {
    public static final String DEFAULT_CURRENCY_ID =
        CurrencyIds.VOID_BYTE.toString();
    public static final String DISPLAY_NAME = "虚空字节（VB）";
    public static final String DISPLAY_ABBREVIATION = "VB";

    private CurrencyService() {
    }

    public static boolean isValid(String currencyId) {
        return DEFAULT_CURRENCY_ID.equals(normalize(currencyId));
    }

    public static long availableValue(Player player, String currencyId) {
        if (player == null || !isValid(currencyId)) return 0L;
        long total = 0L;
        for (ItemStack wallet : carriedWallets(player)) {
            long balance = VoidSettlementUnitItem.balance(wallet);
            if (Long.MAX_VALUE - total < balance) return Long.MAX_VALUE;
            total += balance;
        }
        return total;
    }

    public static PaymentResult take(ServerPlayer player, String currencyId,
                                     long amount) {
        if (amount <= 0L) return PaymentResult.success(PaymentReceipt.EMPTY);
        if (player == null || !isValid(currencyId)) return PaymentResult.invalid();
        if (availableValue(player, currencyId) < amount) {
            return PaymentResult.insufficient();
        }

        List<WalletDelta> debited = new ArrayList<>();
        long remaining = amount;
        for (ItemStack wallet : carriedWallets(player)) {
            if (remaining <= 0L) break;
            long balance = VoidSettlementUnitItem.balance(wallet);
            long debit = Math.min(balance, remaining);
            if (debit <= 0L) continue;
            VoidSettlementUnitItem.setBalance(wallet, balance - debit);
            debited.add(new WalletDelta(wallet, debit));
            remaining -= debit;
        }
        if (remaining > 0L) {
            restoreDebited(debited);
            return PaymentResult.insufficient();
        }
        player.getInventory().setChanged();
        return PaymentResult.success(new PaymentReceipt(player, debited));
    }

    public static boolean give(ServerPlayer player, String currencyId,
                               long amount) {
        CreditResult result = credit(player, currencyId, amount);
        if (!result.success()) return false;
        result.receipt().complete();
        return true;
    }

    /** Credits the first Void Settlement Unit carried by the player. */
    public static CreditResult credit(ServerPlayer player, String currencyId,
                                      long amount) {
        if (player == null || !isValid(currencyId) || amount < 0L) {
            return CreditResult.failure();
        }
        if (amount == 0L) return CreditResult.success(CreditReceipt.EMPTY);

        List<ItemStack> wallets = carriedWallets(player);
        if (wallets.isEmpty()) return CreditResult.failure();
        ItemStack wallet = wallets.getFirst();
        long oldBalance = VoidSettlementUnitItem.balance(wallet);
        VoidSettlementUnitItem.setBalance(wallet, oldBalance + amount);
        player.getInventory().setChanged();
        return CreditResult.success(new CreditReceipt(player,
            new WalletDelta(wallet, amount)));
    }

    public static String displayName(String currencyId) {
        return isValid(currencyId) ? DISPLAY_NAME : currencyId;
    }

    /** Compact unit used by space-constrained physical instruments. */
    public static String displayAbbreviation(String currencyId) {
        return isValid(currencyId) ? DISPLAY_ABBREVIATION : currencyId;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static List<ItemStack> carriedWallets(Player player) {
        List<ItemStack> result = new ArrayList<>();
        collectWallets(player.getInventory().items, result);
        collectWallets(player.getInventory().offhand, result);
        return result;
    }

    private static void collectWallets(List<ItemStack> stacks,
                                       List<ItemStack> result) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()
                && stack.is(ModItems.VOID_SETTLEMENT_UNIT.get())) {
                result.add(stack);
            }
        }
    }

    private static void restoreDebited(List<WalletDelta> deltas) {
        for (int i = deltas.size() - 1; i >= 0; i--) {
            WalletDelta delta = deltas.get(i);
            VoidSettlementUnitItem.setBalance(delta.stack(),
                VoidSettlementUnitItem.balance(delta.stack()) + delta.amount());
        }
    }

    private static void removeCredit(WalletDelta delta) {
        VoidSettlementUnitItem.setBalance(delta.stack(),
            VoidSettlementUnitItem.balance(delta.stack()) - delta.amount());
    }

    private record WalletDelta(ItemStack stack, long amount) {
    }

    public record PaymentResult(Status status, PaymentReceipt receipt) {
        public static PaymentResult success(PaymentReceipt receipt) {
            return new PaymentResult(Status.SUCCESS, receipt);
        }

        public static PaymentResult invalid() {
            return new PaymentResult(Status.INVALID_CURRENCY,
                PaymentReceipt.EMPTY);
        }

        public static PaymentResult insufficient() {
            return new PaymentResult(Status.INSUFFICIENT,
                PaymentReceipt.EMPTY);
        }

        public boolean success() {
            return status == Status.SUCCESS;
        }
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
        private static final CreditReceipt EMPTY = new CreditReceipt(null,
            null);
        private final ServerPlayer player;
        private final WalletDelta credit;
        private boolean closed;

        private CreditReceipt(ServerPlayer player, WalletDelta credit) {
            this.player = player;
            this.credit = credit;
        }

        public void complete() {
            this.closed = true;
        }

        public void refund() {
            if (this.closed) return;
            this.closed = true;
            if (this.credit != null) removeCredit(this.credit);
            if (this.player != null) this.player.getInventory().setChanged();
        }
    }

    public static final class PaymentReceipt {
        private static final PaymentReceipt EMPTY = new PaymentReceipt(null,
            List.of());
        private final ServerPlayer player;
        private final List<WalletDelta> debited;
        private boolean closed;

        private PaymentReceipt(ServerPlayer player,
                               List<WalletDelta> debited) {
            this.player = player;
            this.debited = List.copyOf(debited);
        }

        public void complete() {
            this.closed = true;
        }

        public void refund() {
            if (this.closed) return;
            this.closed = true;
            restoreDebited(this.debited);
            if (this.player != null) this.player.getInventory().setChanged();
        }
    }
}
