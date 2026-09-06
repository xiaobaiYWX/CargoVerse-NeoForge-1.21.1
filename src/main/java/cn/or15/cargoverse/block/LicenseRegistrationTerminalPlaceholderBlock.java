package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.network.OpenLicenseRegistrationAdminScreenPacket;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.action.WorldUiDispatchResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Three-wide, two-high, two-deep license-registration terminal. */
public final class LicenseRegistrationTerminalPlaceholderBlock
    extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final ThreadLocal<Boolean> CLEANING_UP = ThreadLocal.withInitial(() -> false);
    private static final VoxelShape FULL = Shapes.block();
    private static final VoxelShape BACK_HALF_NORTH = Block.box(0, 0, 8, 16, 16, 16);
    private static final VoxelShape BACK_HALF_EAST = Block.box(0, 0, 0, 8, 16, 16);
    private static final VoxelShape BACK_HALF_SOUTH = Block.box(0, 0, 0, 16, 16, 8);
    private static final VoxelShape BACK_HALF_WEST = Block.box(8, 0, 0, 16, 16, 16);

    public LicenseRegistrationTerminalPlaceholderBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F)
            .sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(PART, Part.CONTROLLER));
    }

    @Override protected MapCodec<? extends LicenseRegistrationTerminalPlaceholderBlock> codec() {
        return simpleCodec(properties -> new LicenseRegistrationTerminalPlaceholderBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            BlockPos target = part.position(controller, facing);
            if (part != Part.CONTROLLER && (context.getLevel().isOutsideBuildHeight(target)
                || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target).canBeReplaced(context))) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                                      @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && state.getValue(PART) == Part.CONTROLLER) {
            placeMissingParts(level, pos, state.getValue(FACING));
        }
    }

    public static boolean placeMissingParts(Level level, BlockPos controller, Direction facing) {
        BlockState root = level.getBlockState(controller);
        if (!(root.getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock)
            || root.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockState current = level.getBlockState(part.position(controller, facing));
            if (!current.canBeReplaced() && !isExpectedPart(current, facing, part)) return false;
        }
        for (Part part : Part.values()) {
            if (part != Part.CONTROLLER) level.setBlock(part.position(controller, facing),
                root.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
                                      BlockState replacement, boolean moved) {
        if (!level.isClientSide && !state.is(replacement.getBlock()) && !CLEANING_UP.get()) {
            BlockPos controller = controllerPosition(pos, state);
            Direction facing = state.getValue(FACING);
            CLEANING_UP.set(true);
            try {
                for (Part part : Part.values()) {
                    BlockPos target = part.position(controller, facing);
                    if (isExpectedPart(level.getBlockState(target), facing, part)) {
                        level.removeBlock(target, false);
                    }
                }
            } finally {
                CLEANING_UP.set(false);
            }
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                            BlockPos pos, CollisionContext context) {
        if (state.getValue(PART).localDepth != 0) return FULL;
        return switch (state.getValue(FACING)) {
            case NORTH -> BACK_HALF_NORTH;
            case EAST -> BACK_HALF_EAST;
            case SOUTH -> BACK_HALF_SOUTH;
            case WEST -> BACK_HALF_WEST;
            default -> FULL;
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.LICENSE_REGISTRATION_TERMINAL.get().create(pos, state) : null;
    }

    @Nullable
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return null;
        return createTickerHelper(type, ModBlockEntities.LICENSE_REGISTRATION_TERMINAL.get(),
            LicenseRegistrationTerminalBlockEntity::serverTick);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
                                                          BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return interact(state, pos, player, hit).kind()
            == WorldUiDispatchResult.Kind.PASS
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                                         Level level, BlockPos pos, Player player,
                                                         InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
        WorldUiDispatchResult result = interact(state, pos, player, hit);
        if (result.kind() != WorldUiDispatchResult.Kind.PASS) {
            return ItemInteractionResult.sidedSuccess(false);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static WorldUiDispatchResult interact(BlockState state,
                                                   BlockPos pos,
                                                   Player player,
                                                   BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return WorldUiDispatchResult.pass();
        }
        WorldUiDispatchResult result = WorldUiInteractionService.GLOBAL.dispatch(
            serverPlayer, pos, hit);
        if (result.kind() != WorldUiDispatchResult.Kind.PASS) return result;
        return openAdmin(state, pos, player)
            ? WorldUiDispatchResult.handled() : result;
    }

    private static boolean openAdmin(BlockState state, BlockPos pos, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)
            || !CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel())
                .isEnabled(player.getUUID())) return false;
        BlockPos controller = controllerPosition(pos, state);
        if (!(serverPlayer.serverLevel().getBlockEntity(controller)
            instanceof LicenseRegistrationTerminalBlockEntity terminal)) return false;
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenLicenseRegistrationAdminScreenPacket(controller,
                terminal.getTradePointId(), terminal.getSpawnPointId()));
        return true;
    }

    @Override public Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                                 BlockPos partPos,
                                                                 BlockState partState) {
        BlockPos controller = controllerPosition(partPos, partState);
        BlockState state = level.getBlockState(controller);
        return isExpectedPart(state, partState.getValue(FACING), Part.CONTROLLER)
            ? Optional.of(controller) : Optional.empty();
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    public static BlockPos controllerPosition(BlockPos partPos, BlockState state) {
        Part part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return partPos.relative(facing.getClockWise(), -part.localX)
            .below(part.localY).relative(facing.getOpposite(), -part.localDepth);
    }

    private static boolean isExpectedPart(BlockState state, Direction facing, Part part) {
        return state.getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock
            && state.getValue(FACING) == facing && state.getValue(PART) == part;
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller, BlockState root) {
        if (!(root.getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock)
            || root.getValue(PART) != Part.CONTROLLER) return false;
        Direction facing = root.getValue(FACING);
        for (Part part : Part.values()) {
            if (!isExpectedPart(level.getBlockState(part.position(controller, facing)), facing, part)) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        LOWER_FRONT_LEFT("lower_front_left", -1, 0, 0), CONTROLLER("controller", 0, 0, 0),
        LOWER_FRONT_RIGHT("lower_front_right", 1, 0, 0), LOWER_BACK_LEFT("lower_back_left", -1, 0, 1),
        LOWER_BACK_CENTER("lower_back_center", 0, 0, 1), LOWER_BACK_RIGHT("lower_back_right", 1, 0, 1),
        UPPER_FRONT_LEFT("upper_front_left", -1, 1, 0),
        UPPER_BACK_LEFT("upper_back_left", -1, 1, 1),
        UPPER_BACK_CENTER("upper_back_center", 0, 1, 1), UPPER_BACK_RIGHT("upper_back_right", 1, 1, 1);

        private final String name;
        private final int localX, localY, localDepth;
        Part(String name, int localX, int localY, int localDepth) {
            this.name = name; this.localX = localX; this.localY = localY; this.localDepth = localDepth;
        }
        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX).above(localY)
                .relative(facing.getOpposite(), localDepth);
        }
        @Override public String getSerializedName() { return name; }
    }
}
