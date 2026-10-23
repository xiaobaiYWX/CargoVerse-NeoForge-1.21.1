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
    private static final VoxelShape MAST_SHAPE = Shapes.or(
        Block.box(5, 0, 5, 11, 2, 11), Block.box(7, 0, 7, 9, 15, 9)).optimize();
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
    private final PlayerCargoTerminalType terminalType;

    public PlayerCargoTerminalBlock(PlayerCargoTerminalType terminalType) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 1200.0F)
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
        if (stack.is(com.simibubi.create.AllItems.WRENCH.get())) {
            var result = cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.form(serverPlayer.serverLevel(), pos, player.getUUID());
            player.displayClientMessage(Component.translatable(result.translationKey()), true);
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
        if (!(player instanceof ServerPlayer serverPlayer)
            || !(level.getBlockEntity(controller) instanceof PlayerCargoTerminalBlockEntity terminal)) {
            return InteractionResult.PASS;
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
        return state.getValue(PART) == Part.MAST ? MAST_SHAPE : Shapes.block();
    }
    @Override protected VoxelShape getCollisionShape(BlockState state,
                                                      net.minecraft.world.level.BlockGetter level,
                                                      BlockPos pos,
                                                      CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override protected void onRemove(BlockState state, Level level,
                                      BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        BlockPos controller = controllerPosition(pos, state);
        Direction facing = state.getValue(FACING);
        TerminalControllerLifecycle.removeTerminal(level, pos, state, newState,
            PART, Part.CONTROLLER, parts(),
            part -> part.position(controller, facing), () -> {
                if (level.getBlockEntity(controller)
                    instanceof PlayerCargoTerminalBlockEntity terminal) {
                    terminal.dissolveArea();
                    terminal.unbind();
                }
            });
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override public float getDestroyProgress(BlockState state, Player player,
                                              BlockGetter level, BlockPos pos) {
        BlockPos controller = controllerPosition(pos, state);
        if (level.getBlockEntity(controller)
            instanceof PlayerCargoTerminalBlockEntity terminal) {
            if (terminal.ownerId() != null
                && !terminal.ownerId().equals(player.getUUID())) return 0.0F;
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
        return controllerState.getBlock() instanceof PlayerCargoTerminalBlock
            && TerminalControllerLifecycle.hasController(level, controller,
                controllerState, PART, Part.CONTROLLER);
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
        TOP_BACK_RIGHT("top_back_right", 1, 1, -1),
        MAST("mast", 1, 2, -1);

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
