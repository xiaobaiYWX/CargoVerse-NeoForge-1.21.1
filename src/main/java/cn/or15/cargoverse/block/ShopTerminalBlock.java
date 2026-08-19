package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShopTerminalBlock extends BaseEntityBlock {
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty EXTENSION = BooleanProperty.create("extension");
    public static final BooleanProperty HAS_OUTPUT = BooleanProperty.create("has_output");
    private static final VoxelShape BLOCK_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public ShopTerminalBlock() {
        super(Properties.of()
            .strength(-1.0F, 3600000.0F)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(EXTENSION, false)
            .setValue(HAS_OUTPUT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new ShopTerminalBlock());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(EXTENSION) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos rootPos = rootPos(pos, state);
        BlockEntity blockEntity = level.getBlockEntity(rootPos);
        if (blockEntity instanceof ShopTerminalBlockEntity terminal && player instanceof ServerPlayer serverPlayer) {
            if (state.getValue(EXTENSION)) {
                terminal.open(serverPlayer);
            } else {
                terminal.useOutputSide(serverPlayer);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0.0F;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BLOCK_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = BlockPlacementFacing.horizontalFacingPlayer(context);
        BlockPos extensionPos = context.getClickedPos().relative(extensionDirection(facing));
        if (!context.getLevel().getWorldBorder().isWithinBounds(extensionPos)
            || !context.getLevel().getBlockState(extensionPos).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState()
            .setValue(FACING, facing)
            .setValue(EXTENSION, false)
            .setValue(HAS_OUTPUT, false);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide && !state.getValue(EXTENSION)) {
            BlockPos extensionPos = pos.relative(extensionDirection(state));
            level.setBlock(extensionPos, state.setValue(EXTENSION, true).setValue(HAS_OUTPUT, false), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockPos otherPos = state.getValue(EXTENSION)
                ? pos.relative(extensionDirection(state).getOpposite())
                : pos.relative(extensionDirection(state));
            BlockState otherState = level.getBlockState(otherPos);
            if (otherState.is(this) && otherState.getValue(EXTENSION) != state.getValue(EXTENSION)) {
                level.removeBlock(otherPos, false);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, EXTENSION, HAS_OUTPUT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(EXTENSION) ? null : ModBlockEntities.SHOP_TERMINAL.get().create(pos, state);
    }

    private static BlockPos rootPos(BlockPos pos, BlockState state) {
        return state.getValue(EXTENSION) ? pos.relative(extensionDirection(state).getOpposite()) : pos;
    }

    private static Direction extensionDirection(BlockState state) {
        return extensionDirection(state.getValue(FACING));
    }

    private static Direction extensionDirection(Direction facing) {
        return facing.getClockWise();
    }
}
