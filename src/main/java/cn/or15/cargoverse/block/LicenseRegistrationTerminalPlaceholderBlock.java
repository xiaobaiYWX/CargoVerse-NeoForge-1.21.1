package cn.or15.cargoverse.block;

import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/** Temporary registration point used until the license terminal is designed. */
public final class LicenseRegistrationTerminalPlaceholderBlock extends Block {
    public LicenseRegistrationTerminalPlaceholderBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F)
            .sound(SoundType.METAL));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack,
                                               BlockState state, Level level,
                                               BlockPos pos, Player player,
                                               InteractionHand hand,
                                               BlockHitResult hit) {
        if (!stack.is(ModItems.PLAYER_SHIPPING_PROFILE.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.sidedSuccess(true);
        }
        if (!(level instanceof ServerLevel serverLevel)
            || !(player instanceof ServerPlayer serverPlayer)) {
            return ItemInteractionResult.FAIL;
        }

        PlayerShippingProfileSavedData.Registration result =
            PlayerShippingProfileSavedData.get(serverLevel).register(
                serverPlayer.getUUID(), serverPlayer.getGameProfile().getName(),
                System.currentTimeMillis());
        String messageKey = result.newlyRegistered()
            ? "message.cargoverse.player_shipping_profile.registered"
            : "message.cargoverse.player_shipping_profile.already_registered";
        serverPlayer.displayClientMessage(Component.translatable(messageKey,
            result.licenseId()), true);
        return ItemInteractionResult.sidedSuccess(false);
    }
}
