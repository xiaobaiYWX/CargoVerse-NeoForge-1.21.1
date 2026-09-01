package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** One-block development fixture used to preview reusable surface-UI instruments. */
public final class InstrumentTestBlock extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public InstrumentTestBlock() {
        this(Properties.of()
            .mapColor(MapColor.COLOR_BLACK)
            .strength(2.0F, 6.0F)
            .sound(SoundType.METAL));
    }

    private InstrumentTestBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends InstrumentTestBlock> codec() {
        return simpleCodec(InstrumentTestBlock::new);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING,
            context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModBlockEntities.INSTRUMENT_TEST.get().create(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               net.minecraft.world.level.Level level,
                                               BlockPos pos, Player player,
                                               InteractionHand hand,
                                               BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        return result.kind() == WorldUiDispatchResult.Kind.PASS
            ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state,
                                                net.minecraft.world.level.Level level,
                                                BlockPos pos, Player player,
                                                BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        return WorldUiInteractionService.GLOBAL.dispatch(serverPlayer, pos, hit)
            .kind() == WorldUiDispatchResult.Kind.PASS
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                       BlockPos partPos,
                                                       BlockState partState) {
        return partState.getBlock() == this
            ? Optional.of(partPos.immutable()) : Optional.empty();
    }
}
