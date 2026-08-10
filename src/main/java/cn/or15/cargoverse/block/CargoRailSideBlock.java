package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;

/** Invisible secondary occupancy block belonging to a three-block-wide rail node. */
public final class CargoRailSideBlock extends Block {
    public static final DirectionProperty CENTER_DIRECTION = DirectionProperty.create("center_direction");
    private static final ThreadLocal<Boolean> CENTER_CLEANUP = ThreadLocal.withInitial(() -> false);

    public CargoRailSideBlock() {
        super(Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(CENTER_DIRECTION, Direction.EAST));
    }

    @Override protected MapCodec<? extends Block> codec() { return simpleCodec(properties -> new CargoRailSideBlock()); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(CENTER_DIRECTION); }

    public static BlockPos center(BlockPos sidePos, BlockState state) {
        return sidePos.relative(state.getValue(CENTER_DIRECTION));
    }

    public static void removeFromCenter(Level level, BlockPos pos) {
        CENTER_CLEANUP.set(true);
        try { level.removeBlock(pos, false); }
        finally { CENTER_CLEANUP.set(false); }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!CargoRailBlock.isCreateWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos center = center(pos, state);
        BlockState centerState = level.getBlockState(center);
        if (player.isShiftKeyDown()
            && level.getBlockEntity(center) instanceof cn.or15.cargoverse.blockentity.CargoRailBlockEntity rail
            && rail.hasPath()) {
            return CargoRailBlock.clearNodeConnections(level, center, centerState);
        }
        return CargoRailBlock.rotateUnconnectedNode(level, center, centerState);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos center = center(pos, state);
        if (!level.isClientSide && level.getBlockState(center).is(ModBlocks.CARGO_RAIL.get())) {
            level.destroyBlock(center, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !CENTER_CLEANUP.get()) {
            BlockPos center = center(pos, state);
            if (level.getBlockState(center).is(ModBlocks.CARGO_RAIL.get())) level.destroyBlock(center, true);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
