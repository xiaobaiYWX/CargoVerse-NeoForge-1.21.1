package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;
import java.util.EnumMap;
import java.util.Map;

/** Sloped instrument base with up to four installed modules. */
public final class VehicleInstrumentBaseBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final Map<Direction, VoxelShape> SHAPES = createShapes();
    public static final IntegerProperty INSTRUMENTS =
        IntegerProperty.create("instruments", 0, VehicleInstrumentModules.MAX_SIZE);

    public VehicleInstrumentBaseBlock() {
        this(Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    }

    private VehicleInstrumentBaseBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(INSTRUMENTS, 0));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        // Leave secondary use to the existing wrench pickup/destruction path.
        if (player.isShiftKeyDown() || !AllItems.WRENCH.isIn(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (player.isSpectator() || !player.getAbilities().mayBuild || !level.mayInteract(player, pos)) {
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VehicleInstrumentBlockEntity instrument) {
            ItemStack removed = instrument.removeNextModule();
            if (!removed.isEmpty()) {
                player.getInventory().placeItemBackInInventory(removed);
                IWrenchable.playRemoveSound(level, pos);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean movedByPiston) {
        if (!state.is(next.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof VehicleInstrumentBlockEntity instrument) {
            instrument.dropModules();
        }
        super.onRemove(state, level, pos, next, movedByPiston);
    }

    @Override
    protected MapCodec<? extends VehicleInstrumentBaseBlock> codec() {
        return simpleCodec(VehicleInstrumentBaseBlock::new);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, INSTRUMENTS);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VehicleInstrumentBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
            : createTickerHelper(type, ModBlockEntities.VEHICLE_INSTRUMENT.get(), VehicleInstrumentBlockEntity::serverTick);
    }

    private static Map<Direction, VoxelShape> createShapes() {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        VoxelShape north = Shapes.or(Block.box(0, 0, 0, 16, 11, 16), Block.box(0, 11, 12, 16, 16, 16));
        // One-model-pixel steps approximate the authored sloping solid without a full-cube selection box.
        for (int z = 0; z < 12; z++) {
            double top = Math.max(11.0D, 16.0D - (11.0D - z) * Math.tan(Math.toRadians(22.5D)));
            north = Shapes.or(north, Block.box(0.1D, 11, z, 15.9D, top, z + 1));
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape[] shape = {Shapes.empty()};
            north.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
                var a = WorldUiSurfaceTransforms.rotatePointForFacing(new Vec3(x0, y0, z0), facing);
                var b = WorldUiSurfaceTransforms.rotatePointForFacing(new Vec3(x1, y1, z1), facing);
                shape[0] = Shapes.or(shape[0], Shapes.box(Math.min(a.x, b.x), y0, Math.min(a.z, b.z),
                    Math.max(a.x, b.x), y1, Math.max(a.z, b.z)));
            });
            shapes.put(facing, shape[0].optimize());
        }
        return Map.copyOf(shapes);
    }
}
