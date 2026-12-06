package cn.or15.cargoverse.item;

import cn.or15.cargoverse.network.OpenPlayerShippingProfilePacket;
import cn.or15.cargoverse.player.PlayerShippingProfileViewService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Portable entry point for the new player shipping profile interface. */
public final class PlayerShippingProfileItem extends Item {
    public PlayerShippingProfileItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                   InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel
            && player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer,
                new OpenPlayerShippingProfilePacket(
                    PlayerShippingProfileViewService.create(serverLevel,
                        serverPlayer)));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
