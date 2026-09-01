package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.network.OpenContainerLoaderAdminScreenPacket;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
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

/** Three-wide, two-high and two-deep container-loader terminal. */
public final class ContainerLoaderBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP =
        ThreadLocal.withInitial(() -> false);

    public ContainerLoaderBlock() {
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
    protected MapCodec<? extends ContainerLoaderBlock> codec() {
        return simpleCodec(properties -> new ContainerLoaderBlock());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controllerPos = context.getClickedPos();
        for (Part part : Part.values()) {
            if (!part.structural() || part == Part.CONTROLLER) continue;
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
        if (!level.isClientSide && state.getValue(PART) == Part.CONTROLLER) {
            placeMissingParts(level, pos, state.getValue(FACING));
        }
    }

    public static boolean placeMissingParts(Level level, BlockPos controllerPos,
                                            Direction facing) {
        BlockState controller = level.getBlockState(controllerPos);
        if (!(controller.getBlock() instanceof ContainerLoaderBlock)
            || controller.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            if (!part.structural() || part == Part.CONTROLLER) continue;
            BlockState current = level.getBlockState(part.position(controllerPos, facing));
            if (!current.canBeReplaced() && !isExpectedPart(current, facing, part)) {
                return false;
            }
        }
        for (Part part : Part.values()) {
            if (!part.structural() || part == Part.CONTROLLER) continue;
            level.setBlock(part.position(controllerPos, facing),
                controller.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    /** Removes the one legacy upper-front placeholder without breaking the terminal. */
    public static void removeLegacyPlaceholder(Level level,
                                               BlockPos controllerPos,
                                               Direction facing) {
        BlockPos legacyPos = Part.TOP_FRONT_RIGHT.position(controllerPos, facing);
        if (!isExpectedPart(level.getBlockState(legacyPos), facing,
            Part.TOP_FRONT_RIGHT)) return;
        CLEANING_UP.set(true);
        try {
            level.removeBlock(legacyPos, false);
        } finally {
            CLEANING_UP.set(false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (!state.getValue(PART).structural()) {
            super.onRemove(state, level, pos, newState, movedByPiston);
            return;
        }
        if (!level.isClientSide && !state.is(newState.getBlock()) && !CLEANING_UP.get()) {
            BlockPos controllerPos = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos partPos = part.position(controllerPos, facing);
                    if (isExpectedPart(level.getBlockState(partPos), facing, part)) {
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
    protected VoxelShape getShape(BlockState state, BlockGetter level,
                                  BlockPos pos, CollisionContext context) {
        return state.getValue(PART).structural()
            ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level,
                                            BlockPos pos, CollisionContext context) {
        return state.getValue(PART).structural()
            ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               Level level, BlockPos pos,
                                               Player player, InteractionHand hand,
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

    private static WorldUiDispatchResult interact(BlockState state, BlockPos pos,
                                                   Player player,
                                                   BlockHitResult hit) {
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
            instanceof ContainerLoaderBlockEntity loader)) return result;
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenContainerLoaderAdminScreenPacket(
                controllerPos, loader.tradePointId(), loader.scanOffsetX(),
                loader.scanOffsetY(), loader.scanOffsetZ(),
                loader.scanWidthX(), loader.scanWidthY(), loader.scanWidthZ()));
        return WorldUiDispatchResult.handled();
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                       BlockPos partPos,
                                                       BlockState partState) {
        if (!(partState.getBlock() instanceof ContainerLoaderBlock)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState controllerState = level.getBlockState(controller);
        return isExpectedPart(controllerState, partState.getValue(FACING),
            Part.CONTROLLER) ? Optional.of(controller) : Optional.empty();
    }

    @Override
    protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.CONTAINER_LOADER.get().create(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,
                                                                  BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return null;
        return createTickerHelper(type, ModBlockEntities.CONTAINER_LOADER.get(),
            ContainerLoaderBlockEntity::serverTick);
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
        return partPos.relative(facing.getClockWise(), -part.localX())
            .below(part.localY()).relative(facing, -part.localDepth());
    }

    private static boolean isExpectedPart(BlockState state, Direction facing,
                                          Part part) {
        return state.getBlock() instanceof ContainerLoaderBlock
            && state.getValue(FACING) == facing
            && state.getValue(PART) == part;
    }

    public static boolean isComplete(BlockGetter level, BlockPos controllerPos,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof ContainerLoaderBlock)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            if (!part.structural()) continue;
            if (!isExpectedPart(level.getBlockState(part.position(controllerPos, facing)),
                facing, part)) return false;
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
        // Kept as a legacy serialized value so existing worlds can be cleaned safely.
        TOP_FRONT_RIGHT("top_front_right", 1, 1, 0, false),
        TOP_BACK_LEFT("top_back_left", -1, 1, -1),
        TOP_BACK_CENTER("top_back_center", 0, 1, -1),
        TOP_BACK_RIGHT("top_back_right", 1, 1, -1);

        private final String serializedName;
        private final int localX;
        private final int localY;
        private final int localDepth;
        private final boolean structural;

        Part(String serializedName, int localX, int localY, int localDepth) {
            this(serializedName, localX, localY, localDepth, true);
        }

        Part(String serializedName, int localX, int localY, int localDepth,
             boolean structural) {
            this.serializedName = serializedName;
            this.localX = localX;
            this.localY = localY;
            this.localDepth = localDepth;
            this.structural = structural;
        }

        public int localX() { return this.localX; }
        public int localY() { return this.localY; }
        public int localDepth() { return this.localDepth; }
        public boolean structural() { return this.structural; }

        public BlockPos position(BlockPos controllerPos, Direction facing) {
            return controllerPos.relative(facing.getClockWise(), this.localX)
                .above(this.localY).relative(facing, this.localDepth);
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }
}
