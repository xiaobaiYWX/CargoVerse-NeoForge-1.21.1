package cn.or15.cargoverse.item;

import cn.or15.cargoverse.registry.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Physical wallet containing the player's transferable Void Bytes. */
public final class VoidSettlementUnitItem extends Item {
    public static final long MAX_BALANCE = 1_000_000L;

    public VoidSettlementUnitItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static long balance(ItemStack stack) {
        Long stored = stack.get(ModDataComponents.VOID_BYTE_BALANCE);
        return stored == null ? 0L
            : Math.min(MAX_BALANCE, Math.max(0L, stored));
    }

    public static void setBalance(ItemStack stack, long balance) {
        if (balance <= 0L) {
            stack.remove(ModDataComponents.VOID_BYTE_BALANCE);
        } else {
            stack.set(ModDataComponents.VOID_BYTE_BALANCE,
                Math.min(MAX_BALANCE, balance));
        }
    }

    public static boolean canStore(ItemStack stack, long amount) {
        if (amount < 0L) return false;
        return amount <= MAX_BALANCE - balance(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(
            "item.cargoverse.void_settlement_unit.balance", balance(stack))
            .withStyle(ChatFormatting.AQUA));
    }
}
