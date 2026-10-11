package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.RenderShape;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Breakable 3x2x2 warehouse terminal for a player-operated trade point. */
public final class PlayerWarehouseTerminalBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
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

    public PlayerWarehouseTerminalBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 9.0F)
            .sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING,
            Direction.NORTH).setValue(PART, Part.CONTROLLER));
    }

    @Override protected MapCodec<? extends PlayerWarehouseTerminalBlock> codec() {
        return simpleCodec(ignored -> new PlayerWarehouseTerminalBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos target = part.position(controller, facing);
            if (context.getLevel().isOutsideBuildHeight(target)
                || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                                      @Nullable LivingEntity placer,
                                      ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return;
        for (Part part : Part.values()) {
            if (part != Part.CONTROLLER) {
                level.setBlock(part.position(pos, state.getValue(FACING)),
                    state.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
        if (placer instanceof Player player
            && level.getBlockEntity(pos)
                instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
            terminal.bindNearest(player);
        }
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        Part part = state.getValue(PART);
        if (part.depth != -1) return Shapes.block();
        return switch (state.getValue(FACING)) {
            case NORTH -> FRONT_PLACEHOLDER_NORTH;
            case EAST -> FRONT_PLACEHOLDER_EAST;
            case SOUTH -> FRONT_PLACEHOLDER_SOUTH;
            case WEST -> FRONT_PLACEHOLDER_WEST;
            default -> Shapes.block();
        };
    }

    @Override protected VoxelShape getCollisionShape(BlockState state,
                                                      BlockGetter level,
                                                      BlockPos pos,
                                                      CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get().create(pos, state)
            : null;
    }

    @Nullable
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) {
            return null;
        }
        return createTickerHelper(type,
            ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(),
            PlayerTradePointAuxiliaryBlockEntity::serverTick);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,
                                                         BlockState state,
                                                         Level level,
                                                         BlockPos pos,
                                                         Player player,
                                                         InteractionHand hand,
                                                         BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        WorldUiDispatchResult result = dispatch(player, pos, hit);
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
        if (!(level.getBlockEntity(controller)
            instanceof PlayerTradePointAuxiliaryBlockEntity terminal)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            boolean bound = terminal.bindNearest(player);
            player.displayClientMessage(Component.translatable(bound
                ? "message.cargoverse.player_trade_point.bound"
                : "message.cargoverse.player_trade_point.no_core"), true);
            return InteractionResult.CONSUME;
        }
        return dispatch(player, pos, hit).kind()
            == WorldUiDispatchResult.Kind.PASS
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    private static WorldUiDispatchResult dispatch(Player player, BlockPos pos,
                                                   BlockHitResult hit) {
        return player instanceof ServerPlayer serverPlayer
            ? WorldUiInteractionService.GLOBAL.dispatch(serverPlayer, pos, hit)
            : WorldUiDispatchResult.pass();
    }

    @Override public Optional<BlockPos> resolveWorldUiController(
        ServerLevel level, BlockPos partPos, BlockState partState) {
        if (!(partState.getBlock() instanceof PlayerWarehouseTerminalBlock)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return controllerState.getBlock() == partState.getBlock()
            && controllerState.getValue(FACING) == partState.getValue(FACING)
            && controllerState.getValue(PART) == Part.CONTROLLER
            ? Optional.of(controller) : Optional.empty();
    }

    @Override protected void onRemove(BlockState state, Level level,
                                      BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            if (level.getBlockEntity(controller)
                instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
                terminal.unbind();
            }
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos target = part.position(controller, facing);
                    BlockState current = level.getBlockState(target);
                    if (current.getBlock() == this
                        && current.getValue(FACING) == facing
                        && current.getValue(PART) == part) {
                        level.removeBlock(target, false);
                    }
                }
            } finally {
                CLEANING_UP.set(false);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override public float getDestroyProgress(BlockState state, Player player,
                                              BlockGetter level, BlockPos pos) {
        BlockPos controller = controllerPosition(pos, state);
        if (level.getBlockEntity(controller)
            instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
            var core = terminal.core();
            if (core != null && !core.isOwner(player)) return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    public static BlockPos controllerPosition(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return pos.relative(facing.getClockWise(), -part.localX)
            .below(part.localY).relative(facing, part.depth);
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof PlayerWarehouseTerminalBlock block)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            BlockState state = level.getBlockState(part.position(controller, facing));
            if (state.getBlock() != block || state.getValue(FACING) != facing
                || state.getValue(PART) != part) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        FRONT_EXTENSION_LEFT("front_extension_left", -1, 0, -1),
        FRONT_EXTENSION_CENTER("front_extension_center", 0, 0, -1),
        FRONT_EXTENSION_RIGHT("front_extension_right", 1, 0, -1),
        BOTTOM_FRONT_LEFT("bottom_front_left", -1, 0, 0),
        CONTROLLER("controller", 0, 0, 0),
        BOTTOM_FRONT_RIGHT("bottom_front_right", 1, 0, 0),
        BOTTOM_BACK_LEFT("bottom_back_left", -1, 0, 1),
        BOTTOM_BACK_CENTER("bottom_back_center", 0, 0, 1),
        BOTTOM_BACK_RIGHT("bottom_back_right", 1, 0, 1),
        TOP_FRONT_LEFT("top_front_left", -1, 1, 0),
        TOP_FRONT_CENTER("top_front_center", 0, 1, 0),
        TOP_FRONT_RIGHT("top_front_right", 1, 1, 0),
        TOP_BACK_LEFT("top_back_left", -1, 1, 1),
        TOP_BACK_CENTER("top_back_center", 0, 1, 1),
        TOP_BACK_RIGHT("top_back_right", 1, 1, 1);

        private final String name;
        private final int localX;
        private final int localY;
        private final int depth;

        Part(String name, int localX, int localY, int depth) {
            this.name = name;
            this.localX = localX;
            this.localY = localY;
            this.depth = depth;
        }

        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX)
                .above(localY).relative(facing, -depth);
        }

        @Override public String getSerializedName() { return name; }
    }
}
