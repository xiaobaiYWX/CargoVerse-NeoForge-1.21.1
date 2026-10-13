package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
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
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Three-wide, two-high player trade-point core terminal. */
public final class PlayerTradePointBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART =
        EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP =
        ThreadLocal.withInitial(() -> false);
    private static final VoxelShape FRONT_PLACEHOLDER_NORTH = Block.box(
        0.0D, 0.0D, 8.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_EAST = Block.box(
        0.0D, 0.0D, 0.0D, 8.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_SOUTH = Block.box(
        0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 8.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_WEST = Block.box(
        8.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape UPPER_NORTH = Block.box(
        0.0D, 0.0D, 5.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape UPPER_EAST = Block.box(
        0.0D, 0.0D, 0.0D, 11.0D, 16.0D, 16.0D);
    private static final VoxelShape UPPER_SOUTH = Block.box(
        0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 11.0D);
    private static final VoxelShape UPPER_WEST = Block.box(
        5.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape WALLET_UPPER_NORTH = Block.box(
        0.0D, 0.0D, 5.0D, 16.0D, 6.0D, 16.0D);
    private static final VoxelShape WALLET_UPPER_EAST = Block.box(
        0.0D, 0.0D, 0.0D, 11.0D, 6.0D, 16.0D);
    private static final VoxelShape WALLET_UPPER_SOUTH = Block.box(
        0.0D, 0.0D, 0.0D, 16.0D, 6.0D, 11.0D);
    private static final VoxelShape WALLET_UPPER_WEST = Block.box(
        5.0D, 0.0D, 0.0D, 16.0D, 6.0D, 16.0D);

    public PlayerTradePointBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 1200.0F)
            .sound(SoundType.COPPER).noOcclusion()
            .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    @Override protected MapCodec<? extends PlayerTradePointBlock> codec() {
        return simpleCodec(properties -> new PlayerTradePointBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos target = part.position(controller, facing);
            if (context.getLevel().isOutsideBuildHeight(target)
                || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target)
                    .canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos,
                                      BlockState state,
                                      @Nullable LivingEntity placer,
                                      ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) {
            return;
        }
        for (Part part : Part.values()) {
            if (part != Part.CONTROLLER) {
                level.setBlock(part.position(pos, state.getValue(FACING)),
                    state.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
        if (placer instanceof Player player
            && level.getBlockEntity(pos)
                instanceof PlayerTradePointBlockEntity core) {
            core.setOwner(player.getUUID(), player.getName().getString());
        }
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,
                                                         BlockState state,
                                                         Level level,
                                                         BlockPos pos,
                                                         Player player,
                                                         InteractionHand hand,
                                                         BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockPos controller = controllerPosition(pos, state);
        if (stack.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            && isSettlementSlotPart(state)
            && level.getBlockEntity(controller)
                instanceof PlayerTradePointBlockEntity core) {
            if (!core.isOwner(player)) {
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.player_trade_point.owner_only"), true);
            } else if (core.hasSettlementUnit()) {
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.player_trade_point.wallet_occupied"), true);
            } else if (core.installSettlementUnit(stack)) {
                // The installed wallet is the exact value-bearing item, so even
                // creative players must relinquish the held stack here.
                stack.shrink(1);
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.player_trade_point.wallet_installed"), true);
            }
            return ItemInteractionResult.sidedSuccess(false);
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        return result.kind() == WorldUiDispatchResult.Kind.PASS
            ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.sidedSuccess(false);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state,
                                                          Level level,
                                                          BlockPos pos,
                                                          Player player,
                                                          BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos controller = controllerPosition(pos, state);
        if (player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(controller)
                instanceof PlayerTradePointBlockEntity core) {
            if (isSettlementSlotPart(state) && core.hasSettlementUnit()) {
                if (!core.isOwner(player)) {
                    player.displayClientMessage(Component.translatable(
                        "message.cargoverse.player_trade_point.owner_only"), true);
                } else if (core.isOpen()) {
                    player.displayClientMessage(Component.translatable(
                        "message.cargoverse.player_trade_point.pause_before_wallet_removal"),
                        true);
                } else {
                    ItemStack removed = core.removeSettlementUnit();
                    if (!removed.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(removed);
                    }
                    player.displayClientMessage(Component.translatable(
                        "message.cargoverse.player_trade_point.wallet_removed"), true);
                }
                return InteractionResult.CONSUME;
            }
            WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL
                .dispatch(serverPlayer, pos, hit);
            if (result.kind() != WorldUiDispatchResult.Kind.PASS) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    @Override protected void onRemove(BlockState state, Level level,
                                      BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            if (level.getBlockEntity(controller)
                instanceof PlayerTradePointBlockEntity core) {
                core.unregister();
                ItemStack settlementUnit = core.removeSettlementUnit();
                if (!settlementUnit.isEmpty()) {
                    popResource(level, controller, settlementUnit);
                }
            }
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos target = part.position(controller, facing);
                    BlockState current = level.getBlockState(target);
                    if (isExpectedPart(current, facing, part)) {
                        level.removeBlock(target, false);
                    }
                }
            } finally {
                CLEANING_UP.set(false);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        Part part = state.getValue(PART);
        if (part.depth == 1) {
            return switch (state.getValue(FACING)) {
                case NORTH -> FRONT_PLACEHOLDER_NORTH;
                case EAST -> FRONT_PLACEHOLDER_EAST;
                case SOUTH -> FRONT_PLACEHOLDER_SOUTH;
                case WEST -> FRONT_PLACEHOLDER_WEST;
                default -> Shapes.block();
            };
        }
        boolean upper = part.localY == 1;
        boolean walletPart = part == Part.TOP_RIGHT;
        return switch (state.getValue(FACING)) {
            case NORTH -> walletPart ? WALLET_UPPER_NORTH
                : upper ? UPPER_NORTH : Shapes.block();
            case EAST -> walletPart ? WALLET_UPPER_EAST
                : upper ? UPPER_EAST : Shapes.block();
            case SOUTH -> walletPart ? WALLET_UPPER_SOUTH
                : upper ? UPPER_SOUTH : Shapes.block();
            case WEST -> walletPart ? WALLET_UPPER_WEST
                : upper ? UPPER_WEST : Shapes.block();
            default -> Shapes.block();
        };
    }

    @Override protected VoxelShape getCollisionShape(BlockState state,
                                                      BlockGetter level,
                                                      BlockPos pos,
                                                      CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,
                                                 BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.PLAYER_TRADE_POINT.get().create(pos, state)
            : null;
    }

    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T>
        getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.PLAYER_TRADE_POINT.get(),
            (serverLevel, pos, blockState, core) ->
                PlayerTradePointBlockEntity.serverTick(
                    (ServerLevel)serverLevel, pos, blockState, core));
    }

    @Override public float getDestroyProgress(BlockState state, Player player,
                                              BlockGetter level, BlockPos pos) {
        BlockPos controller = controllerPosition(pos, state);
        if (level.getBlockEntity(controller)
            instanceof PlayerTradePointBlockEntity core
            && (!core.isOwner(player)
                || core.hasPendingLegacyWarehouse())) return 0.0F;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos partPos,
                                               BlockState state) {
        Part part = state.getValue(PART);
        return partPos.relative(state.getValue(FACING).getClockWise(),
            -part.localX).below(part.localY)
            .relative(state.getValue(FACING), -part.depth);
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof PlayerTradePointBlock block)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            BlockState state = level.getBlockState(part.position(controller, facing));
            if (state.getBlock() != block || state.getValue(FACING) != facing
                || state.getValue(PART) != part) return false;
        }
        return true;
    }

    @Override public Optional<BlockPos> resolveWorldUiController(
        ServerLevel level, BlockPos partPos, BlockState partState) {
        if (!(partState.getBlock() instanceof PlayerTradePointBlock block)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return controllerState.getBlock() == block
            && controllerState.getValue(FACING) == partState.getValue(FACING)
            && controllerState.getValue(PART) == Part.CONTROLLER
            ? Optional.of(controller) : Optional.empty();
    }

    private static boolean isExpectedPart(BlockState state, Direction facing,
                                          Part part) {
        return state.getBlock() instanceof PlayerTradePointBlock
            && state.getValue(FACING) == facing
            && state.getValue(PART) == part;
    }

    private static boolean isSettlementSlotPart(BlockState state) {
        // Positive local X is the upper-left block when looking at the
        // terminal's front, and it contains the authored wallet model group.
        return state.getValue(PART) == Part.TOP_RIGHT;
    }

    public enum Part implements StringRepresentable {
        FRONT_EXTENSION_LEFT("front_extension_left", -1, 0, 1),
        FRONT_EXTENSION_CENTER("front_extension_center", 0, 0, 1),
        FRONT_EXTENSION_RIGHT("front_extension_right", 1, 0, 1),
        BOTTOM_LEFT("bottom_left", -1, 0, 0),
        CONTROLLER("controller", 0, 0, 0),
        BOTTOM_RIGHT("bottom_right", 1, 0, 0),
        TOP_LEFT("top_left", -1, 1, 0),
        TOP_CENTER("top_center", 0, 1, 0),
        TOP_RIGHT("top_right", 1, 1, 0);

        private final String serializedName;
        private final int localX;
        private final int localY;
        private final int depth;

        Part(String serializedName, int localX, int localY, int depth) {
            this.serializedName = serializedName;
            this.localX = localX;
            this.localY = localY;
            this.depth = depth;
        }

        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX)
                .above(localY).relative(facing, depth);
        }

        @Override public String getSerializedName() {
            return serializedName;
        }
    }
}
