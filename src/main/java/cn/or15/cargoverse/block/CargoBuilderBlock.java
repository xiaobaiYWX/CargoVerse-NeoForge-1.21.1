package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.*;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

import java.util.List;
import java.util.Optional;

/** Three-wide body with a raised central control panel; only the center owns inventory. */
public final class CargoBuilderBlock extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public CargoBuilderBlock() {
        super(
                Properties.ofFullCopy(Blocks.CRAFTING_TABLE)
                        .strength(3)
                        .noOcclusion()
                        .pushReaction(PushReaction.BLOCK));
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(PART, Part.CONTROLLER));
    }

    @Override
    protected MapCodec<? extends CargoBuilderBlock> codec() {
        return simpleCodec(p -> new CargoBuilderBlock());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        for (Part part : Part.values()) {
            BlockPos at = part.position(context.getClickedPos(), facing);
            if (!context.getLevel().hasChunkAt(at)
                    || context.getLevel().isOutsideBuildHeight(at)
                    || !context.getLevel().getWorldBorder().isWithinBounds(at)
                    || !context.getLevel().getBlockState(at).canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, LivingEntity who, ItemStack item) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return;
        placeMissingParts(level, pos, state.getValue(FACING));
        if (who instanceof Player player
                && level.getBlockEntity(pos) instanceof CargoBuilderBlockEntity be)
            be.setOwner(player.getUUID());
    }

    public static boolean placeMissingParts(Level level, BlockPos pos, Direction facing) {
        BlockState main = level.getBlockState(pos);
        if (!(main.getBlock() instanceof CargoBuilderBlock)
                || main.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            BlockPos at = part.position(pos, facing);
            if (!level.hasChunkAt(at)
                    || level.isOutsideBuildHeight(at)
                    || !level.getWorldBorder().isWithinBounds(at)) return false;
            BlockState current = level.getBlockState(at);
            if (!current.canBeReplaced() && !current.equals(main.setValue(PART, part)))
                return false;
        }
        for (Part part : Part.values())
            if (part != Part.CONTROLLER)
                level.setBlock(
                        part.position(pos, facing), main.setValue(PART, part), Block.UPDATE_ALL);
        return true;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case LEFT, RIGHT -> Block.box(0, 0, 0, 16, 8, 16);
            case UPPER -> Block.box(0, 0, 0, 16, 6, 16);
            default -> Shapes.block();
        };
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return getShape(s, l, p, c);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(cn.or15.cargoverse.registry.ModItems.CARGO_BLUEPRINT.get())) {
            if (!level.isClientSide && player instanceof ServerPlayer server
                && level.getBlockEntity(controllerPosition(pos,state)) instanceof CargoBuilderBlockEntity be)
                be.transferBlueprint(server,hand);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        return interact(player, pos, hit) == WorldUiDispatchResult.Kind.PASS
                ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (interact(player,pos,hit) != WorldUiDispatchResult.Kind.PASS) return InteractionResult.SUCCESS;
        if (player.getMainHandItem().isEmpty() && player instanceof ServerPlayer server
            && level.getBlockEntity(controllerPosition(pos,state)) instanceof CargoBuilderBlockEntity be) {
            be.transferBlueprint(server,InteractionHand.MAIN_HAND);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static WorldUiDispatchResult.Kind interact(
            Player player, BlockPos pos, BlockHitResult hit) {
        return player instanceof ServerPlayer server
                ? WorldUiInteractionService.GLOBAL.dispatch(server, pos, hit).kind()
                : WorldUiDispatchResult.Kind.PASS;
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(
            ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos controller = controllerPosition(pos, state);
        BlockState main = level.getBlockState(controller);
        return main.is(state.getBlock())
                        && main.getValue(PART) == Part.CONTROLLER
                        && main.getValue(FACING) == state.getValue(FACING)
                ? Optional.of(controller)
                : Optional.empty();
    }

    @Override
    protected void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        BlockPos controller = controllerPosition(pos, state);
        TerminalControllerLifecycle.removeTerminal(
                level,
                pos,
                state,
                replacement,
                PART,
                Part.CONTROLLER,
                List.of(Part.values()),
                part -> part.position(controller, state.getValue(FACING)),
                () -> {
                    if (level.getBlockEntity(controller) instanceof CargoBuilderBlockEntity be)
                        be.dismantle();
                });
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
                ? new CargoBuilderBlockEntity(pos, state)
                : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(PART) != Part.CONTROLLER
                ? null
                : createTickerHelper(
                        type, ModBlockEntities.CARGO_BUILDER.get(), CargoBuilderBlockEntity::tick);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos at, BlockState state) {
        Part part = state.getValue(PART);
        return at.relative(state.getValue(FACING).getClockWise(), -part.x).below(part.y);
    }

    public static boolean isComplete(BlockGetter level, BlockPos pos, BlockState main) {
        if (!(main.getBlock() instanceof CargoBuilderBlock)
                || main.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values())
            if (!level.getBlockState(part.position(pos, main.getValue(FACING)))
                    .equals(main.setValue(PART, part))) return false;
        return true;
    }

    public enum Part implements StringRepresentable {
        CONTROLLER(0, 0),
        LEFT(-1, 0),
        RIGHT(1, 0),
        UPPER(0, 1);
        private final int x, y;

        Part(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public BlockPos position(BlockPos main, Direction facing) {
            return main.relative(facing.getClockWise(), x).above(y);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
