package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Structural placeholder for a straight cargo rail.
 *
 * <p>AXIS is the local track tangent and FACING is the mounting surface's
 * outward normal. Together they define every valid floor, wall and ceiling
 * orientation without orientation-specific coordinate code.</p>
 */
public final class CargoRailBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public CargoRailBlock() {
        super(Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0F, 6.0F)
            .sound(SoundType.STONE)
            .noOcclusion());
        registerDefaultState(stateDefinition.any()
            .setValue(AXIS, Direction.Axis.X)
            .setValue(FACING, Direction.UP)
            .setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends CargoRailBlock> codec() {
        return simpleCodec(properties -> new CargoRailBlock());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoRailBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.CARGO_RAIL.get()) return null;
        return (tickerLevel, pos, tickerState, blockEntity) ->
            CargoRailBlockEntity.serverTick(tickerLevel, pos, tickerState, (CargoRailBlockEntity) blockEntity);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction.Axis axis = placementAxis(context, face);
        BlockState result = defaultBlockState()
            .setValue(AXIS, axis)
            .setValue(FACING, face)
            .setValue(POWERED, false);
        if (!result.canSurvive(context.getLevel(), context.getClickedPos())) return null;
        Direction side = positiveDirection(crossAxis(axis, face.getAxis()));
        return context.getLevel().getBlockState(context.getClickedPos().relative(side)).canBeReplaced(context)
            && context.getLevel().getBlockState(context.getClickedPos().relative(side.getOpposite())).canBeReplaced(context)
            ? result : null;
    }

    /** Shared node/interface placement axis constrained to the clicked mounting plane. */
    public static Direction.Axis placementAxis(BlockPlaceContext context, Direction face) {
        Direction.Axis axis = BlockPlacementFacing.sixWayFacingPlayer(context).getAxis();
        if (axis != face.getAxis()) return axis;
        axis = context.getHorizontalDirection().getAxis();
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != face.getAxis()) return direction.getAxis();
        }
        return axis;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!isCreateWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isShiftKeyDown()
            && level.getBlockEntity(pos) instanceof CargoRailBlockEntity rail
            && rail.hasPath()) {
            return clearNodeConnections(level, pos, state);
        }
        return rotateUnconnectedNode(level, pos, state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction outward = state.getValue(FACING);
        BlockPos supportPos = pos.relative(outward.getOpposite());
        return level.getBlockState(supportPos).isFaceSturdy(level, supportPos, outward);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        Direction side = positiveDirection(crossAxis(state.getValue(AXIS), state.getValue(FACING).getAxis()));
        level.setBlock(pos.relative(side), ModBlocks.CARGO_RAIL_SIDE.get().defaultBlockState()
            .setValue(CargoRailSideBlock.CENTER_DIRECTION, side.getOpposite()), Block.UPDATE_ALL);
        level.setBlock(pos.relative(side.getOpposite()), ModBlocks.CARGO_RAIL_SIDE.get().defaultBlockState()
            .setValue(CargoRailSideBlock.CENTER_DIRECTION, side), Block.UPDATE_ALL);
    }

    public static boolean canPlaceCompleteNode(LevelReader level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CargoRailBlock) || !level.getBlockState(pos).canBeReplaced()
            || !state.canSurvive(level, pos)) return false;
        Direction side = positiveDirection(crossAxis(state.getValue(AXIS), state.getValue(FACING).getAxis()));
        return level.getBlockState(pos.relative(side)).canBeReplaced()
            && level.getBlockState(pos.relative(side.getOpposite())).canBeReplaced();
    }

    public static boolean placeCompleteNode(Level level, BlockPos pos, BlockState state) {
        if (!canPlaceCompleteNode(level, pos, state)) return false;
        Direction side = positiveDirection(crossAxis(state.getValue(AXIS), state.getValue(FACING).getAxis()));
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return false;
        placeSide(level, pos.relative(side), side.getOpposite());
        placeSide(level, pos.relative(side.getOpposite()), side);
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.Y || rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }
        return state.setValue(AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X)
            .setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, FACING, POWERED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, net.minecraft.core.BlockPos pos,
                                  CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, net.minecraft.core.BlockPos pos,
                                           CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            CargoRailBlockEntity.permanentlyRemove(level, pos, true);
            Direction side = positiveDirection(crossAxis(state.getValue(AXIS), state.getValue(FACING).getAxis()));
            removeSide(level, pos.relative(side));
            removeSide(level, pos.relative(side.getOpposite()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void removeSide(Level level, BlockPos pos) {
        if (level.getBlockState(pos).is(ModBlocks.CARGO_RAIL_SIDE.get())) {
            CargoRailSideBlock.removeFromCenter(level, pos);
        }
    }

    static ItemInteractionResult rotateUnconnectedNode(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CargoRailBlock)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.getBlockEntity(pos) instanceof CargoRailBlockEntity rail && rail.hasPath()) {
            return ItemInteractionResult.FAIL;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;

        Direction.Axis oldAxis = state.getValue(AXIS);
        Direction.Axis normalAxis = state.getValue(FACING).getAxis();
        Direction.Axis newAxis = null;
        for (Direction.Axis candidate : Direction.Axis.values()) {
            if (candidate != oldAxis && candidate != normalAxis) {
                newAxis = candidate;
                break;
            }
        }
        if (newAxis == null) return ItemInteractionResult.FAIL;

        Direction oldSide = positiveDirection(crossAxis(oldAxis, normalAxis));
        Direction newSide = positiveDirection(crossAxis(newAxis, normalAxis));
        BlockPos newPositive = pos.relative(newSide);
        BlockPos newNegative = pos.relative(newSide.getOpposite());
        if (!isAvailableSide(level, newPositive, pos, oldSide)
            || !isAvailableSide(level, newNegative, pos, oldSide)) {
            return ItemInteractionResult.FAIL;
        }

        removeSide(level, pos.relative(oldSide));
        removeSide(level, pos.relative(oldSide.getOpposite()));
        level.setBlock(pos, state.setValue(AXIS, newAxis), Block.UPDATE_ALL);
        placeSide(level, newPositive, newSide.getOpposite());
        placeSide(level, newNegative, newSide);
        return ItemInteractionResult.SUCCESS;
    }

    static ItemInteractionResult clearNodeConnections(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CargoRailBlock)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof CargoRailBlockEntity rail) || !rail.hasPath()) {
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide) rail.clearPaths();
        return ItemInteractionResult.SUCCESS;
    }

    private static boolean isAvailableSide(Level level, BlockPos candidate, BlockPos center, Direction oldSide) {
        if (candidate.equals(center.relative(oldSide)) || candidate.equals(center.relative(oldSide.getOpposite()))) return true;
        return level.getBlockState(candidate).canBeReplaced();
    }

    private static void placeSide(Level level, BlockPos pos, Direction centerDirection) {
        level.setBlock(pos, ModBlocks.CARGO_RAIL_SIDE.get().defaultBlockState()
            .setValue(CargoRailSideBlock.CENTER_DIRECTION, centerDirection), Block.UPDATE_ALL);
    }

    static boolean isCreateWrench(ItemStack stack) {
        return !stack.isEmpty() && ResourceLocation.fromNamespaceAndPath("create", "wrench")
            .equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static Direction.Axis crossAxis(Direction.Axis track, Direction.Axis normal) {
        for (Direction.Axis axis : Direction.Axis.values()) if (axis != track && axis != normal) return axis;
        throw new IllegalStateException("Rail tangent and surface normal must differ");
    }

    private static Direction positiveDirection(Direction.Axis axis) {
        return switch (axis) { case X -> Direction.EAST; case Y -> Direction.UP; case Z -> Direction.SOUTH; };
    }

}
