package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.StringRepresentable;

public class CargoDockingConnectorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<ConnectorState> CONNECTOR_STATE = EnumProperty.create("connector_state", ConnectorState.class);

    private static final VoxelShape SHAPE = Shapes.block();

    public CargoDockingConnectorBlock() {
        super(Properties.of()
            .strength(3.0F, 12.0F)
            .noOcclusion()
            .pushReaction(PushReaction.NORMAL));
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(CONNECTOR_STATE, ConnectorState.OFF));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new CargoDockingConnectorBlock());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack,
                                              BlockState state,
                                              Level level,
                                              BlockPos pos,
                                              Player player,
                                              InteractionHand hand,
                                              net.minecraft.world.phys.BlockHitResult hitResult) {
        if (!isCreateWrench(stack)) {
            if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity connector) {
                int slot = connector.getDockingGroupSlot(hitResult.getLocation());
                if (slot >= 0) connector.setDockingGroupItem(slot == 0, stack);
                else return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (level.isClientSide && level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity connector
                && connector.getDockingGroupSlot(hitResult.getLocation()) < 0) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            level.destroyBlock(pos, true, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, net.minecraft.world.phys.BlockHitResult hitResult) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity connector) {
            int slot = connector.getDockingGroupSlot(hitResult.getLocation());
            if (slot >= 0) connector.setDockingGroupItem(slot == 0, ItemStack.EMPTY);
            else if (player.isShiftKeyDown()) connector.clearDockingGroupItems();
        }
        if (level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity connector
            && (connector.getDockingGroupSlot(hitResult.getLocation()) >= 0 || player.isShiftKeyDown())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
            .setValue(FACING, context.getNearestLookingDirection().getOpposite())
            .setValue(CONNECTOR_STATE, ConnectorState.OFF);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide) {
            updatePoweredState(level, pos, state);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            updatePoweredState(level, pos, state);
        }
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
        builder.add(FACING, CONNECTOR_STATE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoDockingPortBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (blockEntityType != ModBlockEntities.CARGO_DOCKING_PORT.get()) {
            return null;
        }
        return (tickerLevel, pos, tickerState, blockEntity) -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity) blockEntity;
            if (tickerLevel.isClientSide) {
                CargoDockingPortBlockEntity.clientTick(tickerLevel, pos, tickerState, connector);
            } else {
                CargoDockingPortBlockEntity.serverTick(tickerLevel, pos, tickerState, connector);
            }
        };
    }

    private void updatePoweredState(Level level, BlockPos pos, BlockState state) {
        boolean powered = level.hasNeighborSignal(pos);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof CargoDockingPortBlockEntity connector) {
            connector.handleRedstoneSignal(powered);
        }
    }

    public enum ConnectorState implements StringRepresentable {
        OFF("off"),
        SEARCHING("searching"),
        CONNECTED("connected");

        private final String serializedName;

        ConnectorState(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }

    private static boolean isCreateWrench(ItemStack stack) {
        return !stack.isEmpty() && ResourceLocation.fromNamespaceAndPath("create", "wrench")
            .equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
