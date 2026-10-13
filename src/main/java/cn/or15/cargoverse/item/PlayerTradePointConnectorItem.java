package cn.or15.cargoverse.item;

import cn.or15.cargoverse.playertrade.PlayerTradePointConnectorSessionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Selects and links the components of a player-operated trade point. */
public final class PlayerTradePointConnectorItem extends Item {
    public PlayerTradePointConnectorItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,
        Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND
            && player instanceof ServerPlayer serverPlayer) {
            PlayerTradePointConnectorSessionService.clear(serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
