package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.network.OpenCargoUnloaderAdminScreenPacket;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Three-wide, two-high and two-deep cargo-unloader terminal. */
public final class CargoUnloaderBlock extends BaseEntityBlock
    implements WorldUiPart {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART =
        EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP =
        ThreadLocal.withInitial(() -> false);

    public CargoUnloaderBlock() {
        super(Properties.of().mapColor(MapColor.METAL)
            .strength(3.0F, 12.0F).sound(SoundType.COPPER)
            .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    @Override
    protected MapCodec<? extends CargoUnloaderBlock> codec() {
        return simpleCodec(properties -> new CargoUnloaderBlock());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos partPos = part.position(controller, facing);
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

    private static boolean placeMissingParts(Level level, BlockPos controller,
                                             Direction facing) {
        BlockState controllerState = level.getBlockState(controller);
        if (!(controllerState.getBlock() instanceof CargoUnloaderBlock)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockState current = level.getBlockState(part.position(controller,
                facing));
            if (!current.canBeReplaced()
                && !isExpectedPart(current, facing, part)) return false;
        }
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            level.setBlock(part.position(controller, facing),
                controllerState.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState nextState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(nextState.getBlock())
            && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos partPos = part.position(controller, facing);
                    if (isExpectedPart(level.getBlockState(partPos), facing,
                        part)) level.removeBlock(partPos, false);
                }
            } finally {
                CLEANING_UP.set(false);
            }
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
        if (result.kind() != WorldUiDispatchResult.Kind.PASS
            || !CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel())
                .isEnabled(serverPlayer.getUUID())) return result;
        BlockPos controller = controllerPosition(pos, state);
        if (!(serverPlayer.serverLevel().getBlockEntity(controller)
            instanceof CargoUnloaderBlockEntity unloader)) {
            return result;
        }
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenCargoUnloaderAdminScreenPacket(controller,
                unloader.getTradePointId(), unloader.getScanOffsetX(),
                unloader.getScanOffsetY(), unloader.getScanOffsetZ(),
                unloader.getScanWidthX(), unloader.getScanWidthY(),
                unloader.getScanWidthZ()));
        return WorldUiDispatchResult.handled();
    }

    @Override
    public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                       BlockPos partPos,
                                                       BlockState partState) {
        if (!(partState.getBlock() instanceof CargoUnloaderBlock)) {
            return Optional.empty();
        }
        BlockPos controller = controllerPosition(partPos, partState);
        return isExpectedPart(level.getBlockState(controller),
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
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level,
                                           BlockPos pos,
                                           CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.CARGO_UNLOADER.get().create(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,
                                                                  BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return null;
        return createTickerHelper(type, ModBlockEntities.CARGO_UNLOADER.get(),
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
        return partPos.relative(facing.getClockWise(), -part.localX())
            .below(part.localY()).relative(facing, -part.localDepth());
    }

    private static boolean isExpectedPart(BlockState state, Direction facing,
                                          Part part) {
        return state.getBlock() instanceof CargoUnloaderBlock
            && state.getValue(FACING) == facing
            && state.getValue(PART) == part;
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller,
                                     BlockState controllerState) {
        if (!(controllerState.getBlock() instanceof CargoUnloaderBlock)
            || controllerState.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = controllerState.getValue(FACING);
        for (Part part : Part.values()) {
            if (!isExpectedPart(level.getBlockState(part.position(controller,
                facing)), facing, part)) return false;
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
