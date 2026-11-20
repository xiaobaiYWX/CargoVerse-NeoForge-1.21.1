package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import java.util.List;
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

/** Warehouse console with a third-layer visual mast and a ground-level management corner. */
public final class PlayerWarehouseTerminalBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
    private static final VoxelShape FRONT_PLACEHOLDER_NORTH = Block.box(
        0.0D, 0.0D, 8.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_EAST = Block.box(
        0.0D, 0.0D, 0.0D, 8.0D, 16.0D, 16.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_SOUTH = Block.box(
        0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 8.0D);
    private static final VoxelShape FRONT_PLACEHOLDER_WEST = Block.box(
        8.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape MAST_SHAPE = Block.box(6, 0, 6, 10, 16, 10);

    public PlayerWarehouseTerminalBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 1200.0F)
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
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        Part part = state.getValue(PART);
        if (part == Part.MAST) return MAST_SHAPE;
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
        if (stack.is(cn.or15.cargoverse.registry.ModItems.LOGISTICS_TUNNEL_ENTRANCE.get()))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(com.simibubi.create.AllItems.WRENCH.get())) {
            if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
            if (player instanceof ServerPlayer serverPlayer) {
                var result = cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.form(serverPlayer.serverLevel(), pos, player.getUUID());
                player.displayClientMessage(Component.translatable(result.translationKey()), true);
            }
            return ItemInteractionResult.sidedSuccess(false);
        }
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
        if(player instanceof ServerPlayer manager) {
            var device=cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints.resolve(manager.serverLevel(),pos);
            if(device instanceof cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent
                && cn.or15.cargoverse.playertrade.PlayerTradeStationBinding.canManage(manager,device)) {
                // Preserve the device's existing surface controls (e.g. beacon compass calibration).
                var action=cn.or15.cargoverse.worldui.action.WorldUiInteractionService.GLOBAL.dispatch(manager,pos,hit);
                if(action.kind()!=cn.or15.cargoverse.worldui.action.WorldUiDispatchResult.Kind.PASS)return InteractionResult.SUCCESS;
                if(cn.or15.cargoverse.menu.PlayerTradeInventoryMenu.open(manager,device))return InteractionResult.SUCCESS;
            }
        }

        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos controller = controllerPosition(pos, state);
        if (!(level.getBlockEntity(controller)
            instanceof PlayerTradePointAuxiliaryBlockEntity terminal)) {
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
        BlockPos controller = controllerPosition(pos, state);
        Direction facing = state.getValue(FACING);
        TerminalControllerLifecycle.removeTerminal(level, pos, state, newState,
            PART, Part.CONTROLLER, List.of(Part.values()),
            part -> part.position(controller, facing), () -> {
                if (level.getBlockEntity(controller)
                    instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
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
            instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
            if (terminal.ownerId() != null
                    && !terminal.ownerId().equals(player.getUUID())) {
                return 0.0F;
            }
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
        return controllerState.getBlock() instanceof PlayerWarehouseTerminalBlock
            && TerminalControllerLifecycle.hasController(level, controller,
                controllerState, PART, Part.CONTROLLER);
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
        TOP_BACK_RIGHT("top_back_right", 1, 1, 1),
        MAST("mast", 1, 2, 1);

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
