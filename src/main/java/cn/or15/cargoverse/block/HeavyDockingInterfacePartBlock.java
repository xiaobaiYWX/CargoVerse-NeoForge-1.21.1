package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Automatically placed docking half of the two-block heavy interface item. */
public final class HeavyDockingInterfacePartBlock extends Block
    implements com.simibubi.create.content.equipment.wrench.IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final DirectionProperty MOUNT_FACE = DirectionProperty.create("mount_face");
    private static final ThreadLocal<Boolean> CONTROLLER_CLEANUP = ThreadLocal.withInitial(() -> false);
    private static final VoxelShape SHAPE = Shapes.block();

    public HeavyDockingInterfacePartBlock() {
        super(Properties.of().strength(3.0F, 12.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH).setValue(MOUNT_FACE, Direction.UP));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new HeavyDockingInterfacePartBlock());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                            CollisionContext context) {
        return Shapes.empty();
    }

    static void removeFromController(Level level, BlockPos pos) {
        CONTROLLER_CLEANUP.set(true);
        try {
            level.removeBlock(pos, false);
        } finally {
            CONTROLLER_CLEANUP.set(false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                            boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !CONTROLLER_CLEANUP.get()) {
            BlockPos controllerPos = pos.relative(HeavyDockingOrientation.modelRight(
                state.getValue(FACING), state.getValue(MOUNT_FACE)).getOpposite());
            BlockState controller = level.getBlockState(controllerPos);
            if (controller.is(cn.or15.cargoverse.registry.ModBlocks.HEAVY_DOCKING_INTERFACE.get())
                && controller.getValue(RotaryDockingConnectorBlock.FACING) == state.getValue(FACING)
                && controller.getValue(RotaryDockingConnectorBlock.MOUNT_FACE)
                    == state.getValue(MOUNT_FACE)) {
                level.destroyBlock(controllerPos, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public net.minecraft.world.InteractionResult onWrenched(
        BlockState state, net.minecraft.world.item.context.UseOnContext context) {
        BlockPos controllerPos = context.getClickedPos().relative(HeavyDockingOrientation.modelRight(
            state.getValue(FACING), state.getValue(MOUNT_FACE)).getOpposite());
        BlockState controllerState = context.getLevel().getBlockState(controllerPos);
        if (!(controllerState.getBlock() instanceof RotaryDockingConnectorBlock controller)
            || controllerState.getValue(RotaryDockingConnectorBlock.FACING) != state.getValue(FACING)
            || controllerState.getValue(RotaryDockingConnectorBlock.MOUNT_FACE)
                != state.getValue(MOUNT_FACE)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return controller.rotateAssembly(context.getLevel(), controllerPos, controllerState);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
            .setValue(MOUNT_FACE, rotation.rotate(state.getValue(MOUNT_FACE)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return this.rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MOUNT_FACE);
    }
}
