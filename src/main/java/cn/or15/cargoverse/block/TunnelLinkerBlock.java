package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.TunnelLinkerBlockEntity;
import cn.or15.cargoverse.item.TunnelLinkerItem;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

/** An independent address marker. Its mounting face may touch an entrance, but need not. */
public final class TunnelLinkerBlock extends BaseEntityBlock implements IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final java.util.Map<Direction, VoxelShape> SHAPES = shapes();

    public TunnelLinkerBlock() {
        super(Properties.of().strength(1).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(p -> new TunnelLinkerBlock()); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getClickedFace()); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TunnelLinkerBlockEntity(pos, state); }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(level.getBlockEntity(pos) instanceof TunnelLinkerBlockEntity linker) || level.isClientSide) return;
        var target = TunnelLinkerItem.target(stack);
        // Carry the server-configured frequency without loading the distant terminal.
        // The index compares the live device UUID whenever its inventory is accessed.
        if (target != null && target.dimension().equals(level.dimension().location().toString())
            && PlayerTradeFacilityAccess.isStatic(level, pos)) linker.configure(target);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.TUNNEL_LINKER.get(), (l, p, s, be) -> be.refreshEntrance());
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof TunnelLinkerBlockEntity linker) linker.unlink();
        super.onRemove(state, level, pos, next, moving);
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES.get(state.getValue(FACING)); }

    private static java.util.Map<Direction, VoxelShape> shapes() {
        var shapes = new java.util.EnumMap<Direction, VoxelShape>(Direction.class);
        // Only the 4px base occupies collision space; rotate its thickness with the mounting face.
        for (var facing : Direction.values()) {
            double[] a = rotate(facing, 1, 0, 1), b = rotate(facing, 15, 4, 15);
            shapes.put(facing, box(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])));
        }
        return shapes;
    }
    private static double[] rotate(Direction facing, double x, double y, double z) {
        return switch (facing) {
            case UP -> new double[]{x, y, z};
            case DOWN -> new double[]{x, 16-y, 16-z};
            case NORTH -> new double[]{x, z, 16-y};
            case SOUTH -> new double[]{16-x, z, y};
            case EAST -> new double[]{y, z, x};
            case WEST -> new double[]{16-y, z, 16-x};
        };
    }
}
