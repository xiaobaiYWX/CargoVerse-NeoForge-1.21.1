package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.network.OpenProductionLineTerminalAdminScreenPacket;
import cn.or15.cargoverse.registry.ModBlockEntities;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * Scene-sized production-line terminal rendered from one controller block entity.
 *
 * <p>The authored model occupies nine cells inside a 3 x 2 x 2 envelope. Every occupied cell
 * uses the same block id and records only its local part and facing; only the
 * controller owns a block entity and renders the complete model.</p>
 */
public final class ProductionLineTerminalBlock extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP = ThreadLocal.withInitial(() -> false);
    private static final VoxelShape OCCUPIED_CELL = Shapes.block();
    private static final VoxelShape FRONT_HALF_NORTH = Block.box(
        0.0D, 0.0D, 8.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_HALF_EAST = Block.box(
        0.0D, 0.0D, 0.0D, 8.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_HALF_SOUTH = Block.box(
        0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 8.0D);
    private static final VoxelShape FRONT_HALF_WEST = Block.box(
        8.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    public ProductionLineTerminalBlock() {
        super(Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0F, 12.0F)
            .sound(SoundType.COPPER)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    @Override
    protected MapCodec<? extends ProductionLineTerminalBlock> codec() {
        return simpleCodec(properties -> new ProductionLineTerminalBlock());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controllerPos = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos partPos = part.position(controllerPos, facing);
            if (context.getLevel().isOutsideBuildHeight(partPos)
                || !context.getLevel().getWorldBorder().isWithinBounds(partPos)
                || !context.getLevel().getBlockState(partPos).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return;
        placeMissingParts(level, pos, state.getValue(FACING));
    }

    /** Allows structure-placement code to assemble a terminal from a controller state. */
    public static boolean placeMissingParts(Level level, BlockPos controllerPos, Direction facing) {
        BlockState controller = level.getBlockState(controllerPos);
        if (!(controller.getBlock() instanceof ProductionLineTerminalBlock)
            || controller.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos partPos = part.position(controllerPos, facing);
            BlockState current = level.getBlockState(partPos);
            if (!current.canBeReplaced() && !isExpectedPart(current, facing, part)) return false;
        }
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            level.setBlock(part.position(controllerPos, facing), controller
                .setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && !CLEANING_UP.get()) {
            BlockPos controllerPos = controllerPosition(pos, state);
            if (level.getBlockEntity(controllerPos)
                instanceof ProductionLineTerminalBlockEntity terminal) {
                terminal.unregister();
            }
            Direction facing = state.getValue(FACING);
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos partPos = part.position(controllerPos, facing);
                    BlockState candidate = level.getBlockState(partPos);
                    if (isExpectedPart(candidate, facing, part)) {
                        level.removeBlock(partPos, false);
                    }
                }
            } finally {
                CLEANING_UP.set(false);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        Part part = state.getValue(PART);
        if (part.localDepth() == 0) return OCCUPIED_CELL;
        // The lower front row contains only the eight-pixel-deep projecting base.
        // Keep the occupied half adjacent to the controller rather than blocking
        // the empty outer half of the cell.
        return switch (state.getValue(FACING)) {
            case NORTH -> FRONT_HALF_NORTH;
            case EAST -> FRONT_HALF_EAST;
            case SOUTH -> FRONT_HALF_SOUTH;
            case WEST -> FRONT_HALF_WEST;
            default -> OCCUPIED_CELL;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.PRODUCTION_LINE_TERMINAL.get().create(pos, state)
            : null;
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
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return WorldUiDispatchResult.pass();
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        if (result.kind() != WorldUiDispatchResult.Kind.PASS
            || !CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel())
                .isEnabled(serverPlayer.getUUID())) return result;
        BlockPos controllerPos = controllerPosition(pos, state);
        if (!(serverPlayer.serverLevel().getBlockEntity(controllerPos)
            instanceof ProductionLineTerminalBlockEntity terminal)) return result;
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenProductionLineTerminalAdminScreenPacket(controllerPos,
                terminal.tradePointId(), terminal.checkpointBindings()));
        return WorldUiDispatchResult.handled();
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(PART) != Part.CONTROLLER
            ? null : createTickerHelper(type,
                ModBlockEntities.PRODUCTION_LINE_TERMINAL.get(),
                ProductionLineTerminalBlockEntity::serverTick);
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                       BlockPos partPos,
                                                       BlockState partState) {
        if (!(partState.getBlock() instanceof ProductionLineTerminalBlock)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return isExpectedPart(controllerState, partState.getValue(FACING), Part.CONTROLLER)
            ? Optional.of(controller) : Optional.empty();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos partPos, BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        Direction localRight = facing.getClockWise();
        return partPos.relative(localRight, -part.localX())
            .below(part.localY())
            .relative(facing, -part.localDepth());
    }

    private static boolean isExpectedPart(BlockState state, Direction facing, Part part) {
        return state.getBlock() instanceof ProductionLineTerminalBlock
            && state.getValue(FACING) == facing
            && state.getValue(PART) == part;
    }

    public static boolean isComplete(BlockGetter level, BlockPos controllerPos,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof ProductionLineTerminalBlock)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            if (!isExpectedPart(level.getBlockState(part.position(controllerPos, facing)),
                facing, part)) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        BOTTOM_BACK_LEFT("bottom_back_left", -1, 0, 0),
        CONTROLLER("controller", 0, 0, 0),
        BOTTOM_BACK_RIGHT("bottom_back_right", 1, 0, 0),
        BOTTOM_FRONT_LEFT("bottom_front_left", -1, 0, 1),
        BOTTOM_FRONT_CENTER("bottom_front_center", 0, 0, 1),
        BOTTOM_FRONT_RIGHT("bottom_front_right", 1, 0, 1),
        TOP_BACK_LEFT("top_back_left", -1, 1, 0),
        TOP_BACK_CENTER("top_back_center", 0, 1, 0),
        TOP_BACK_RIGHT("top_back_right", 1, 1, 0);

        private final String serializedName;
        private final int localX;
        private final int localY;
        private final int localDepth;

        Part(String serializedName, int localX, int localY, int localDepth) {
            this.serializedName = serializedName;
            this.localX = localX;
            this.localY = localY;
            this.localDepth = localDepth;
        }

        public int localX() {
            return localX;
        }

        public int localY() {
            return localY;
        }

        public int localDepth() {
            return localDepth;
        }

        public BlockPos position(BlockPos controllerPos, Direction facing) {
            return controllerPos.relative(facing.getClockWise(), localX)
                .above(localY)
                .relative(facing, localDepth);
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }
    }
}
