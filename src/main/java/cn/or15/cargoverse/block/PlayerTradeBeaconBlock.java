package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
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
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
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
import java.util.Optional;

/** Breakable 3x3 player trade-point beacon tower rendered by one controller. */
public final class PlayerTradeBeaconBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP =
        ThreadLocal.withInitial(() -> false);
    private static final VoxelShape FULL = Shapes.block();
    private static final VoxelShape MAST = Block.box(
        6.0D, 0.0D, 6.0D, 10.0D, 16.0D, 10.0D);
    private static final VoxelShape ROTOR = Shapes.or(
        Block.box(6.0D, 0.0D, 6.0D, 10.0D, 9.0D, 10.0D),
        Block.box(1.0D, 2.0D, 1.0D, 15.0D, 16.0D, 15.0D));

    public PlayerTradeBeaconBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 1200.0F)
            .sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING,
            Direction.NORTH).setValue(PART, Part.CONTROLLER));
    }

    @Override protected MapCodec<? extends PlayerTradeBeaconBlock> codec() {
        return simpleCodec(ignored -> new PlayerTradeBeaconBlock());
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
                    .canBeReplaced(context)) {
                return null;
            }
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
            if (part == Part.CONTROLLER) continue;
            level.setBlock(part.position(pos, state.getValue(FACING)),
                state.setValue(PART, part), Block.UPDATE_ALL);
        }
        if (level instanceof ServerLevel serverLevel
            && level.getBlockEntity(pos) instanceof PlayerTradePointAuxiliaryBlockEntity beacon) {
            PlayerTradePointBeaconSync.register(serverLevel, beacon);
        }
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        return switch (state.getValue(PART)) {
            case BOTTOM_LEFT, CONTROLLER, BOTTOM_RIGHT -> FULL;
            case MIDDLE_LEFT -> MAST;
            case TOP_LEFT -> ROTOR;
            default -> Shapes.empty();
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
            ? ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get().create(pos,
                state)
            : null;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type,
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
            instanceof PlayerTradePointAuxiliaryBlockEntity beacon)) {
            return InteractionResult.PASS;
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
        if (!(partState.getBlock() instanceof PlayerTradeBeaconBlock block)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return controllerState.getBlock() == block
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
                instanceof PlayerTradePointAuxiliaryBlockEntity beacon) {
                beacon.unbind();
            }
            if (level instanceof ServerLevel serverLevel) {
                PlayerTradePointBeaconSync.remove(serverLevel, controller);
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
            instanceof PlayerTradePointAuxiliaryBlockEntity beacon) {
            if (beacon.ownerId() != null
                && !beacon.ownerId().equals(player.getUUID())) return 0.0F;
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
            .below(part.localY);
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof PlayerTradeBeaconBlock block)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            BlockState state = level.getBlockState(part.position(controller,
                facing));
            if (state.getBlock() != block || state.getValue(FACING) != facing
                || state.getValue(PART) != part) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        BOTTOM_LEFT("bottom_left", -1, 0),
        CONTROLLER("controller", 0, 0),
        BOTTOM_RIGHT("bottom_right", 1, 0),
        MIDDLE_LEFT("middle_left", -1, 1),
        MIDDLE_CENTER("middle_center", 0, 1),
        MIDDLE_RIGHT("middle_right", 1, 1),
        TOP_LEFT("top_left", -1, 2),
        TOP_CENTER("top_center", 0, 2),
        TOP_RIGHT("top_right", 1, 2);

        private final String name;
        private final int localX;
        private final int localY;

        Part(String name, int localX, int localY) {
            this.name = name;
            this.localX = localX;
            this.localY = localY;
        }

        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX)
                .above(localY);
        }

        @Override public String getSerializedName() { return name; }
    }
}
