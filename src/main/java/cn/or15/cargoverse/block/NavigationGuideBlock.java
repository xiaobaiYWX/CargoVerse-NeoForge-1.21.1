package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.navigation.PlayerNavigationService;
import cn.or15.cargoverse.navigation.NavigationGuideConfiguration;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.network.OpenNavigationGuideSettingsPacket;
import cn.or15.cargoverse.network.OpenNavigationGuideMapPacket;
import net.neoforged.neoforge.network.PacketDistributor;

/** Bottom shaft input, horizontal small-cog outputs; the top is not a kinetic port. */
public final class NavigationGuideBlock extends HorizontalKineticBlock
    implements IBE<NavigationGuideBlockEntity>, ICogWheel {
    public NavigationGuideBlock() {
        this(Properties.of().strength(3.0F, 6.0F).noOcclusion());
    }
    private NavigationGuideBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends HorizontalKineticBlock> codec() {
        return simpleCodec(NavigationGuideBlock::new);
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos,
        BlockState state, Direction direction) { return direction == Direction.DOWN; }
    @Override public boolean isSmallCog() { return true; }
    @Override public boolean isLargeCog() { return false; }
    @Override public boolean hideStressImpact() { return true; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
        Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            openSettings(level, pos, player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!stack.is(ModItems.PLAYER_SHIPPING_PROFILE.get())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            var guide = NavigationGuideConfiguration.accessibleGuide(player, level.dimension().location(), pos);
            if (guide == null) return ItemInteractionResult.sidedSuccess(false);
            var target = PlayerNavigationService.target(serverPlayer.serverLevel(), player.getUUID());
            if (target == null) {
                player.displayClientMessage(Component.translatable("message.cargoverse.navigation_guide.select_first"), true);
            } else {
                guide.setDestination(target);
            }
        }
        // Consume the click so the handbook doesn't also open its GUI.
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
        BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            openSettings(level, pos, player);
        } else {
            // Leave off-hand handbook selection available when the main hand is empty.
            if (player.getMainHandItem().isEmpty()
                && player.getOffhandItem().is(ModItems.PLAYER_SHIPPING_PROFILE.get())) return InteractionResult.PASS;
            openEditor(level, pos, player, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void openSettings(Level level, BlockPos pos, Player player) {
        openEditor(level, pos, player, true);
    }

    private static void openEditor(Level level, BlockPos pos, Player player, boolean settings) {
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) return;
        var guide = NavigationGuideConfiguration.accessibleGuide(player, level.dimension().location(), pos);
        if (guide == null) return;
        if (settings) PacketDistributor.sendToPlayer(serverPlayer, new OpenNavigationGuideSettingsPacket(
            level.dimension().location(), pos, guide.pidSettings()));
        else PacketDistributor.sendToPlayer(serverPlayer, new OpenNavigationGuideMapPacket(
            level.dimension().location(), pos, guide.destination()));
    }
    @Override public Class<NavigationGuideBlockEntity> getBlockEntityClass() {
        return NavigationGuideBlockEntity.class;
    }
    @Override public BlockEntityType<? extends NavigationGuideBlockEntity> getBlockEntityType() {
        return ModBlockEntities.NAVIGATION_GUIDE.get();
    }
}
