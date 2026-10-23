package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A passive corner: a valid square must include one matching terminal and two more rods. */
public final class PlayerTradeAreaMarkerBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(
        box(5, 0, 5, 11, 16, 11), box(3, 0, 3, 13, 3, 13));
    private final PlayerTradeAreaType areaType;

    public PlayerTradeAreaMarkerBlock(PlayerTradeAreaType areaType) {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 1200.0F)
            .sound(SoundType.COPPER).noCollission().noOcclusion());
        this.areaType = areaType;
    }

    public PlayerTradeAreaType areaType() { return areaType; }

    @Override protected MapCodec<? extends PlayerTradeAreaMarkerBlock> codec() {
        return simpleCodec(properties -> new PlayerTradeAreaMarkerBlock(areaType));
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos,
                                                           BlockState state) {
        return ModBlockEntities.PLAYER_TRADE_AREA_MARKER.get().create(pos,
            state);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,
        BlockState state, Level level, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hit) {
        if (!isCreateWrench(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        if (!(level instanceof ServerLevel serverLevel)
            || !(player instanceof ServerPlayer serverPlayer)) {
            return ItemInteractionResult.FAIL;
        }
        PlayerTradeAreaFormationService.Result result =
            PlayerTradeAreaFormationService.form(serverLevel, pos, serverPlayer.getUUID());
        player.displayClientMessage(Component.translatable(
            result.translationKey()), true);
        return ItemInteractionResult.sidedSuccess(false);
    }

    @Override protected void onRemove(BlockState state, Level level,
        BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && level.getBlockEntity(pos)
                instanceof PlayerTradeAreaMarkerBlockEntity marker) {
            marker.dissolve();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override public float getDestroyProgress(BlockState state, Player player,
                                               BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos)
            instanceof PlayerTradeAreaMarkerBlockEntity marker
            && marker.ownerId() != null
            && !marker.ownerId().equals(player.getUUID())) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        return SHAPE;
    }

    private static boolean isCreateWrench(ItemStack stack) {
        return !stack.isEmpty() && ResourceLocation.fromNamespaceAndPath(
            "create", "wrench").equals(BuiltInRegistries.ITEM.getKey(
                stack.getItem()));
    }
}
