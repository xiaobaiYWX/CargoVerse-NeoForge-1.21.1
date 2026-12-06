package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Three-wide, two-high and two-deep cargo-unloader terminal. */
public final class CargoUnloaderBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART =
        EnumProperty.create("part", Part.class);

    private final boolean supply;
    private static final List<Part> ACQUISITION_PARTS = List.of(Part.values());
    private static final List<Part> SUPPLY_PARTS = List.copyOf(SupplyTerminalShapes.parts());

    public CargoUnloaderBlock() { this(false); }

    public CargoUnloaderBlock(boolean supply) {
        super(Properties.of().mapColor(MapColor.METAL)
            .strength(3.0F, 12.0F).sound(SoundType.COPPER)
            .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
        this.supply = supply;
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    @Override
    protected MapCodec<? extends CargoUnloaderBlock> codec() {
        return simpleCodec(properties -> new CargoUnloaderBlock(supply));
    }

    public boolean isSupply() { return supply; }

    public List<Part> parts() { return supply ? SUPPLY_PARTS : ACQUISITION_PARTS; }

    public BlockPos position(Part part, BlockPos controller, Direction facing) {
        return supply ? SupplyTerminalShapes.position(part, controller, facing) : part.position(controller, facing);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : parts()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos partPos = position(part, controller, facing);
            if (context.getLevel().isOutsideBuildHeight(partPos)
                || !context.getLevel().getWorldBorder().isWithinBounds(partPos)
                || !context.getLevel().getBlockState(partPos)
                    .canBeReplaced(context)) return null;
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

    public static boolean placeMissingParts(Level level, BlockPos controller,
                                             Direction facing) {
        BlockState controllerState = level.getBlockState(controller);
        if (!(controllerState.getBlock() instanceof CargoUnloaderBlock terminal)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : terminal.parts()) {
            if (part == Part.CONTROLLER) continue;
            BlockState current = level.getBlockState(terminal.position(part, controller, facing));
            if (!current.canBeReplaced()
                && !isExpectedPart(current, terminal, facing, part)) return false;
        }
        for (Part part : terminal.parts()) {
            if (part == Part.CONTROLLER) continue;
            level.setBlock(terminal.position(part, controller, facing),
                controllerState.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState nextState, boolean movedByPiston) {
        BlockPos controller = controllerPosition(pos, state);
        Direction facing = state.getValue(FACING);
        if (parts().contains(state.getValue(PART))) {
            TerminalControllerLifecycle.removeTerminal(level, pos, state, nextState,
                PART, Part.CONTROLLER, parts(),
                part -> position(part, controller, facing));
        }
        super.onRemove(state, level, pos, nextState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               Level level, BlockPos pos,
                                               Player player,
                                               InteractionHand hand,
                                               BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        return interact(state, pos, player, hit).kind()
            == WorldUiDispatchResult.Kind.PASS
            ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level,
                                                BlockPos pos, Player player,
                                                BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return interact(state, pos, player, hit).kind()
            == WorldUiDispatchResult.Kind.PASS
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    private static WorldUiDispatchResult interact(BlockState state,
                                                   BlockPos pos, Player player,
                                                   BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return WorldUiDispatchResult.pass();
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        return result;
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                       BlockPos partPos,
                                                       BlockState partState) {
        if (partState.getBlock() != this || !parts().contains(partState.getValue(PART))) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        return isExpectedPart(level.getBlockState(controller), this,
            partState.getValue(FACING), Part.CONTROLLER)
            ? Optional.of(controller) : Optional.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level,
                                  BlockPos pos, CollisionContext context) {
        return supply ? SupplyTerminalShapes.get(state.getValue(PART), state.getValue(FACING))
            : CargoUnloaderShapes.get(state.getValue(PART), state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level,
                                           BlockPos pos,
                                           CollisionContext context) {
        return supply ? SupplyTerminalShapes.get(state.getValue(PART), state.getValue(FACING))
            : CargoUnloaderShapes.get(state.getValue(PART), state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? (supply ? ModBlockEntities.MATERIAL_SUPPLY_TERMINAL.get() : ModBlockEntities.CARGO_UNLOADER.get()).create(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,
                                                                  BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return null;
        return createTickerHelper(type, supply ? ModBlockEntities.MATERIAL_SUPPLY_TERMINAL.get() : ModBlockEntities.CARGO_UNLOADER.get(),
            CargoUnloaderBlockEntity::serverTick);
    }

    @Override
    protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING,
            rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos partPos,
                                              BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        if (state.getBlock() instanceof CargoUnloaderBlock terminal && terminal.supply)
            return partPos.subtract(terminal.position(part, BlockPos.ZERO, facing));
        return partPos.relative(facing.getClockWise(), -part.localX())
            .below(part.localY()).relative(facing, -part.localDepth());
    }

    private static boolean isExpectedPart(BlockState state, CargoUnloaderBlock terminal, Direction facing,
                                          Part part) {
        return state.is(terminal)
            && state.getValue(FACING) == facing
            && state.getValue(PART) == part;
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof CargoUnloaderBlock terminal)
            || !TerminalControllerLifecycle.hasController(level, controller, controllerState, PART, Part.CONTROLLER)) return false;
        if (!terminal.supply) return true;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : terminal.parts()) {
            BlockPos member = terminal.position(part, controller, facing);
            if (level instanceof Level world && !world.getChunkSource().hasChunk(member.getX() >> 4, member.getZ() >> 4)
                || !isExpectedPart(level.getBlockState(member), terminal, facing, part)) return false;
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
        TOP_FRONT_CENTER("top_front_center", 0, 1, 0),
        TOP_BACK_LEFT("top_back_left", -1, 1, -1),
        TOP_BACK_CENTER("top_back_center", 0, 1, -1),
        TOP_BACK_RIGHT("top_back_right", 1, 1, -1);

        private final String name;
        private final int localX;
        private final int localY;
        private final int localDepth;

        Part(String name, int localX, int localY, int localDepth) {
            this.name = name;
            this.localX = localX;
            this.localY = localY;
            this.localDepth = localDepth;
        }

        public int localX() { return this.localX; }
        public int localY() { return this.localY; }
        public int localDepth() { return this.localDepth; }

        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), this.localX)
                .above(this.localY).relative(facing, this.localDepth);
        }

        @Override
        public String getSerializedName() { return this.name; }
    }
}
