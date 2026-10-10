package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity;
import cn.or15.cargoverse.network.OpenSpecialOrderDeliveryTerminalAdminScreenPacket;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.specialorder.SpecialOrderEndpointType;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Two-wide, two-high special-order delivery console rendered from one controller. */
public final class SpecialOrderTerminalBlock extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP = ThreadLocal.withInitial(() -> false);
    private static final VoxelShape FULL_CELL = Shapes.block();
    private static final VoxelShape FRONT_HALF_NORTH = Block.box(0, 0, 8, 16, 16, 16);
    private static final VoxelShape FRONT_HALF_EAST = Block.box(0, 0, 0, 8, 16, 16);
    private static final VoxelShape FRONT_HALF_SOUTH = Block.box(0, 0, 0, 16, 16, 8);
    private static final VoxelShape FRONT_HALF_WEST = Block.box(8, 0, 0, 16, 16, 16);
    private final SpecialOrderEndpointType endpointType;

    public SpecialOrderTerminalBlock(SpecialOrderEndpointType endpointType) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 12.0F)
            .sound(SoundType.COPPER).noOcclusion().noLootTable()
            .pushReaction(PushReaction.BLOCK));
        this.endpointType = endpointType;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    public SpecialOrderEndpointType endpointType() { return endpointType; }

    @Override
    protected MapCodec<? extends SpecialOrderTerminalBlock> codec() {
        return simpleCodec(properties -> new SpecialOrderTerminalBlock(endpointType));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos target = part.position(controller, facing);
            if (context.getLevel().isOutsideBuildHeight(target)
                || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target).canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && state.getValue(PART) == Part.CONTROLLER) {
            placeMissingParts(level, pos, state.getValue(FACING));
        }
    }

    public static boolean placeMissingParts(Level level, BlockPos controller, Direction facing) {
        BlockState root = level.getBlockState(controller);
        if (!(root.getBlock() instanceof SpecialOrderTerminalBlock)
            || root.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockState current = level.getBlockState(part.position(controller, facing));
            if (!current.canBeReplaced() && !isExpectedPart(current, facing, part)) return false;
        }
        for (Part part : Part.values()) {
            if (part != Part.CONTROLLER) level.setBlock(part.position(controller, facing),
                root.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState next, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(next.getBlock()) && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            if (level.getBlockEntity(controller) instanceof SpecialOrderTerminalBlockEntity terminal) {
                terminal.unregister();
            }
            Direction facing = state.getValue(FACING);
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos target = part.position(controller, facing);
                    if (isExpectedPart(level.getBlockState(target), facing, part)) {
                        level.removeBlock(target, false);
                    }
                }
            } finally {
                CLEANING_UP.set(false);
            }
        }
        super.onRemove(state, level, pos, next, movedByPiston);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        Part part = state.getValue(PART);
        if (part.isTopFront()) return Shapes.empty();
        if (part.localDepth() == 0) return FULL_CELL;
        return switch (state.getValue(FACING)) {
            case NORTH -> FRONT_HALF_NORTH;
            case EAST -> FRONT_HALF_EAST;
            case SOUTH -> FRONT_HALF_SOUTH;
            case WEST -> FRONT_HALF_WEST;
            default -> FULL_CELL;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               Level level, BlockPos pos, Player player,
                                               InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        return interact(player, state, pos, hit).kind() == WorldUiDispatchResult.Kind.PASS
            ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return interact(player, state, pos, hit).kind() == WorldUiDispatchResult.Kind.PASS
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    private static WorldUiDispatchResult interact(Player player, BlockState state,
                                                   BlockPos pos, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) return WorldUiDispatchResult.pass();
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(serverPlayer, pos, hit);
        if (result.kind() != WorldUiDispatchResult.Kind.PASS) return result;
        if (!CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel())
            .isEnabled(serverPlayer.getUUID())) return result;
        BlockPos controller = controllerPosition(pos, state);
        if (!(serverPlayer.serverLevel().getBlockEntity(controller)
            instanceof SpecialOrderTerminalBlockEntity terminal)) return result;
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenSpecialOrderDeliveryTerminalAdminScreenPacket(controller,
                terminal.tradePointId(), terminal.checkpointBindings()));
        return WorldUiDispatchResult.handled();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.SPECIAL_ORDER_TERMINAL.get().create(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(PART) != Part.CONTROLLER ? null
            : createTickerHelper(type, ModBlockEntities.SPECIAL_ORDER_TERMINAL.get(),
                SpecialOrderTerminalBlockEntity::serverTick);
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level, BlockPos partPos,
                                                       BlockState partState) {
        BlockPos controller = controllerPosition(partPos, partState);
        return isExpectedPart(level.getBlockState(controller), partState.getValue(FACING),
            Part.CONTROLLER) ? Optional.of(controller) : Optional.empty();
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos partPos, BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return partPos.relative(facing.getClockWise(), -part.localX())
            .below(part.localY()).relative(facing, -part.localDepth());
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller, BlockState state) {
        if (!(state.getBlock() instanceof SpecialOrderTerminalBlock)
            || state.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = state.getValue(FACING);
        for (Part part : Part.values()) {
            if (!isExpectedPart(level.getBlockState(part.position(controller, facing)), facing, part)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isExpectedPart(BlockState state, Direction facing, Part part) {
        return state.getBlock() instanceof SpecialOrderTerminalBlock
            && state.getValue(FACING) == facing && state.getValue(PART) == part;
    }

    public enum Part implements StringRepresentable {
        BOTTOM_BACK_LEFT("bottom_back_left", -1, 0, 0),
        CONTROLLER("controller", 0, 0, 0),
        BOTTOM_FRONT_LEFT("bottom_front_left", -1, 0, 1),
        BOTTOM_FRONT_RIGHT("bottom_front_right", 0, 0, 1),
        TOP_BACK_LEFT("top_back_left", -1, 1, 0),
        TOP_BACK_RIGHT("top_back_right", 0, 1, 0),
        TOP_FRONT_LEFT("top_front_left", -1, 1, 1),
        TOP_FRONT_RIGHT("top_front_right", 0, 1, 1);

        private final String serializedName;
        private final int localX, localY, localDepth;
        Part(String serializedName, int localX, int localY, int localDepth) {
            this.serializedName = serializedName;
            this.localX = localX;
            this.localY = localY;
            this.localDepth = localDepth;
        }
        public int localX() { return localX; }
        public int localY() { return localY; }
        public int localDepth() { return localDepth; }
        public boolean isTopFront() { return localY == 1 && localDepth == 1; }
        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX)
                .above(localY).relative(facing, localDepth);
        }
        @Override public String getSerializedName() { return serializedName; }
    }
}
