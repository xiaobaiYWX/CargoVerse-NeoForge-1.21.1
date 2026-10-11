package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.StringRepresentable;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/** Breakable player version of the cargo transfer terminal. */
public final class PlayerCargoTerminalBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP =
        ThreadLocal.withInitial(() -> false);
    private final PlayerCargoTerminalType terminalType;

    public PlayerCargoTerminalBlock(PlayerCargoTerminalType terminalType) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 9.0F)
            .sound(SoundType.COPPER).noOcclusion());
        this.terminalType = terminalType;
        registerDefaultState(stateDefinition.any().setValue(FACING,
            Direction.NORTH).setValue(PART, Part.CONTROLLER));
    }
    public PlayerCargoTerminalType terminalType() { return terminalType; }
    @Override protected MapCodec<? extends PlayerCargoTerminalBlock> codec() {
        return simpleCodec(properties -> new PlayerCargoTerminalBlock(terminalType));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : parts()) {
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
    @Override protected void createBlockStateDefinition(
        StateDefinition.Builder<net.minecraft.world.level.block.Block,
            BlockState> builder) { builder.add(FACING, PART); }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.PLAYER_CARGO_TERMINAL.get().create(pos, state)
            : null;
    }

    @Nullable
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.PLAYER_CARGO_TERMINAL.get(),
            PlayerCargoTerminalBlockEntity::serverTick);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos,
                                      BlockState state,
                                      @Nullable LivingEntity placer,
                                      ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && state.getValue(PART) == Part.CONTROLLER) {
            for (Part part : parts()) {
                if (part != Part.CONTROLLER) level.setBlock(
                    part.position(pos, state.getValue(FACING)),
                    state.setValue(PART, part), Block.UPDATE_ALL);
            }
            if (placer instanceof Player player
                && level.getBlockEntity(pos) instanceof PlayerCargoTerminalBlockEntity terminal) {
                terminal.bindNearest(player);
            }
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
        if (!(player instanceof ServerPlayer serverPlayer)
            || !(level.getBlockEntity(controller) instanceof PlayerCargoTerminalBlockEntity terminal)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            boolean bound = terminal.bindNearest(player);
            player.displayClientMessage(Component.translatable(bound
                ? "message.cargoverse.player_trade_point.bound"
                : "message.cargoverse.player_trade_point.no_core"), true);
            return InteractionResult.CONSUME;
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        if (result.kind() != WorldUiDispatchResult.Kind.PASS) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override public Optional<BlockPos> resolveWorldUiController(
        ServerLevel level, BlockPos partPos, BlockState partState) {
        if (!(partState.getBlock() instanceof PlayerCargoTerminalBlock block)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return controllerState.getBlock() == block
            && controllerState.getValue(FACING) == partState.getValue(FACING)
            && controllerState.getValue(PART) == Part.CONTROLLER
            ? Optional.of(controller) : Optional.empty();
    }

    @Override protected VoxelShape getShape(BlockState state,
                                             net.minecraft.world.level.BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        return Shapes.block();
    }
    @Override protected VoxelShape getCollisionShape(BlockState state,
                                                      net.minecraft.world.level.BlockGetter level,
                                                      BlockPos pos,
                                                      CollisionContext context) {
        return Shapes.block();
    }

    @Override protected void onRemove(BlockState state, Level level,
                                      BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            if (level.getBlockEntity(controller)
                instanceof PlayerCargoTerminalBlockEntity terminal) {
                terminal.unbind();
            }
            CLEANING_UP.set(true);
            try {
                for (Part part : parts()) {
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
            instanceof PlayerCargoTerminalBlockEntity terminal) {
            var core = terminal.core();
            if (core != null && !core.isOwner(player)) return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    public List<Part> parts() {
        return terminalType == PlayerCargoTerminalType.UNLOADER
            ? Arrays.asList(Part.values())
            : Arrays.stream(Part.values())
                .filter(part -> part != Part.TOP_FRONT_RIGHT).toList();
    }

    public static BlockPos controllerPosition(BlockPos partPos,
                                               BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return partPos.relative(facing.getClockWise(), -part.localX)
            .below(part.localY).relative(facing, -part.localDepth);
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof PlayerCargoTerminalBlock block)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : block.parts()) {
            BlockState state = level.getBlockState(part.position(controller, facing));
            if (state.getBlock() != block || state.getValue(FACING) != facing
                || state.getValue(PART) != part) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        BOTTOM_FRONT_LEFT("bottom_front_left", -1, 0, 0),
        CONTROLLER("controller", 0, 0, 0),
        BOTTOM_FRONT_RIGHT("bottom_front_right", 1, 0, 0),
        BOTTOM_BACK_LEFT("bottom_back_left", -1, 0, -1),
        BOTTOM_BACK_CENTER("bottom_back_center", 0, 0, -1),
        BOTTOM_BACK_RIGHT("bottom_back_right", 1, 0, -1),
        TOP_FRONT_RIGHT("top_front_right", 1, 1, 0),
        TOP_BACK_LEFT("top_back_left", -1, 1, -1),
        TOP_BACK_CENTER("top_back_center", 0, 1, -1),
        TOP_BACK_RIGHT("top_back_right", 1, 1, -1);

        private final String name;
        private final int localX, localY, localDepth;
        Part(String name, int localX, int localY, int localDepth) {
            this.name = name; this.localX = localX; this.localY = localY;
            this.localDepth = localDepth;
        }
        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX)
                .above(localY).relative(facing, localDepth);
        }
        @Override public String getSerializedName() { return name; }
    }
}
