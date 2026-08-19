package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.RotaryDockingConnectorBlockEntity;
import cn.or15.cargoverse.blockentity.RotaryDockingState;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RotaryDockingConnectorBlock extends DirectionalKineticBlock
    implements IBE<RotaryDockingConnectorBlockEntity>, ICogWheel {
    public static final EnumProperty<VisualState> DOCKING_STATE =
        EnumProperty.create("docking_state", VisualState.class);
    public static final DirectionProperty MOUNT_FACE = DirectionProperty.create("mount_face");
    private static final VoxelShape SHAPE = Shapes.block();

    public RotaryDockingConnectorBlock() {
        super(Properties.of().strength(3.0F, 12.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.defaultBlockState()
            .setValue(DOCKING_STATE, VisualState.OFF).setValue(MOUNT_FACE, Direction.UP));
    }

    @Override
    protected MapCodec<? extends DirectionalKineticBlock> codec() {
        return simpleCodec(properties -> new RotaryDockingConnectorBlock());
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return inputAxis(state.getValue(FACING), state.getValue(MOUNT_FACE));
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, net.minecraft.core.BlockPos pos,
                                   BlockState state, Direction direction) {
        return false;
    }

    @Override
    public boolean isSmallCog() {
        return true;
    }

    @Override
    public boolean isLargeCog() {
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction mountFace = context.getClickedFace();
        BlockState state = this.defaultBlockState()
            .setValue(FACING, HeavyDockingOrientation.placementFront(context, mountFace))
            .setValue(MOUNT_FACE, mountFace)
            .setValue(DOCKING_STATE, VisualState.OFF);
        BlockPos partPos = context.getClickedPos().relative(modelRight(state));
        return context.getLevel().getBlockState(partPos).canBeReplaced(context) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.relative(modelRight(state)),
            cn.or15.cargoverse.registry.ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get()
                .defaultBlockState().setValue(HeavyDockingInterfacePartBlock.FACING,
                    state.getValue(FACING)).setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE,
                    state.getValue(MOUNT_FACE)),
            Block.UPDATE_ALL);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                         boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockPos partPos = pos.relative(modelRight(state));
            BlockState part = level.getBlockState(partPos);
            if (part.is(cn.or15.cargoverse.registry.ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get())
                && part.getValue(HeavyDockingInterfacePartBlock.FACING) == state.getValue(FACING)
                && part.getValue(HeavyDockingInterfacePartBlock.MOUNT_FACE)
                    == state.getValue(MOUNT_FACE)) {
                HeavyDockingInterfacePartBlock.removeFromController(level, partPos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return this.rotateAssembly(context.getLevel(), context.getClickedPos(), state);
    }

    InteractionResult rotateAssembly(Level level, BlockPos controllerPos, BlockState controllerState) {
        VisualState visualState = controllerState.getValue(DOCKING_STATE);
        if (visualState == VisualState.CONNECTED || visualState == VisualState.UNLOCKING) {
            return InteractionResult.PASS;
        }
        Direction oldFacing = controllerState.getValue(FACING);
        Direction mountFace = controllerState.getValue(MOUNT_FACE);
        Direction newFacing = HeavyDockingOrientation.rotateClockwise(oldFacing, mountFace);
        Direction oldRight = HeavyDockingOrientation.modelRight(oldFacing, mountFace);
        Direction newRight = HeavyDockingOrientation.modelRight(newFacing, mountFace);
        BlockPos oldPartPos = controllerPos.relative(oldRight);
        BlockPos newPartPos = controllerPos.relative(newRight);
        BlockState oldPart = level.getBlockState(oldPartPos);
        if (!oldPart.is(cn.or15.cargoverse.registry.ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get())
            || oldPart.getValue(HeavyDockingInterfacePartBlock.FACING) != oldFacing
            || oldPart.getValue(HeavyDockingInterfacePartBlock.MOUNT_FACE) != mountFace
            || !level.getBlockState(newPartPos).canBeReplaced()) return InteractionResult.PASS;

        if (level.getBlockEntity(controllerPos) instanceof RotaryDockingConnectorBlockEntity connector
            && connector.hasPhysicalConnection()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (level.getBlockEntity(controllerPos) instanceof RotaryDockingConnectorBlockEntity connector) {
            connector.prepareForWrenchRotation();
        }
        BlockState rotated = controllerState.setValue(FACING, newFacing);
        HeavyDockingInterfacePartBlock.removeFromController(level, oldPartPos);
        KineticBlockEntity.switchToBlockState(level, controllerPos, rotated);
        level.setBlock(newPartPos,
            cn.or15.cargoverse.registry.ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get()
                .defaultBlockState().setValue(HeavyDockingInterfacePartBlock.FACING, newFacing)
                .setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE, mountFace),
            Block.UPDATE_ALL);
        com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level, controllerPos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, net.minecraft.core.BlockPos pos,
                               CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DOCKING_STATE, MOUNT_FACE);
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
    public Class<RotaryDockingConnectorBlockEntity> getBlockEntityClass() {
        return RotaryDockingConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RotaryDockingConnectorBlockEntity> getBlockEntityType() {
        return ModBlockEntities.HEAVY_DOCKING_INTERFACE.get();
    }

    public enum VisualState implements StringRepresentable {
        OFF("off"), SEARCHING("searching"), ENGAGED_EMPTY("engaged_empty"),
        CONNECTED("connected"), UNLOCKING("unlocking");

        private final String serializedName;

        VisualState(String serializedName) {
            this.serializedName = serializedName;
        }

        public static VisualState from(RotaryDockingState state) {
            return switch (state) {
                case DISCONNECTED -> OFF;
                case SEARCHING -> SEARCHING;
                case ENGAGED_EMPTY -> ENGAGED_EMPTY;
                case CONNECTED -> CONNECTED;
                case UNLOCKING -> UNLOCKING;
            };
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }

    public static Direction.Axis inputAxis(Direction front, Direction up) {
        return HeavyDockingOrientation.modelRight(front, up).getAxis();
    }

    public static Direction modelRight(BlockState state) {
        return HeavyDockingOrientation.modelRight(
            state.getValue(FACING), state.getValue(MOUNT_FACE));
    }
}
