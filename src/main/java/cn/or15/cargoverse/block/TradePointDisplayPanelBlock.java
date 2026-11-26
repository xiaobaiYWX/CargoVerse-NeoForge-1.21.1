package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.TradePointCommodityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointDisplayPanelBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointScreenSize;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import com.mojang.serialization.MapCodec;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Matching panels in one plane form a screen only when their whole island is a supported rectangle. */
public final class TradePointDisplayPanelBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty CONTROLLER = BooleanProperty.create("controller");
    private static final VoxelShape NORTH = box(0, 0, 3, 16, 16, 16);
    private static final VoxelShape EAST = box(0, 0, 0, 13, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 13);
    private static final VoxelShape WEST = box(3, 0, 0, 16, 16, 16);
    private final Kind kind;

    public TradePointDisplayPanelBlock(Kind kind) {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 10.0F)
            .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CONTROLLER, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new TradePointDisplayPanelBlock(kind));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONTROLLER);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                            CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState,
                                     boolean movedByPiston) {
        if (level instanceof ServerLevel server
            && (!oldState.is(this) || state.getValue(FACING) != oldState.getValue(FACING))) {
            server.scheduleTick(pos, this, 1);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        if (level instanceof ServerLevel server
            && (!newState.is(this) || state.getValue(FACING) != newState.getValue(FACING))) {
            if (server.getBlockEntity(pos) instanceof TradePointDisplayPanelBlockEntity panel) {
                recoverLegacyMap(server, pos, panel);
                TradePointTerminalBindingService.removeLoadedTerminal(panel);
            }
            for (Direction side : connections(state.getValue(FACING))) {
                BlockPos neighbor = pos.relative(side);
                if (matches(server, neighbor, state.getValue(FACING))) server.scheduleTick(neighbor, this, 1);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TradePointDisplayPanelBlockEntity panel) {
            recoverLegacyMap(level, pos, panel);
            if (!state.getValue(CONTROLLER) && panel.generatedInstanceId().isBlank()) {
                removePanelEntity(level, pos);
            }
        }
        assemble(level, pos, state.getValue(FACING));
    }

    private static void recoverLegacyMap(ServerLevel level, BlockPos pos, TradePointDisplayPanelBlockEntity panel) {
        if (panel instanceof TradePointProsperityPanelBlockEntity prosperity) {
            ItemStack oldMap = prosperity.takeLegacyMap();
            if (!oldMap.isEmpty()) {
                popResource(level, pos, oldMap);
                panel.setChanged();
            }
        }
    }

    public void stageStructurePanel(WorldGenLevel level, BlockPos pos, BlockState state, String instanceId) {
        if (level.getBlockEntity(pos) instanceof TradePointDisplayPanelBlockEntity existing
            && (!TradePointTerminalBindingService.needsInitialization(existing) || !existing.generatedInstanceId().isBlank())) return;
        // Generation only writes to its current chunk. Assembly waits for normal server ticks.
        BlockState loose = state.setValue(CONTROLLER, false);
        if (state != loose) level.setBlock(pos, loose, Block.UPDATE_CLIENTS);
        var panel = createPanelEntity(pos, loose);
        panel.stageGeneratedBinding(instanceId);
        var chunk = level.getChunk(pos);
        // WorldGenRegion may have left a DUMMY tag for the loose block.
        chunk.removeBlockEntity(pos);
        chunk.setBlockEntity(panel);
        chunk.setUnsaved(true);
        level.scheduleTick(pos, this, 1);
    }

    private void assemble(ServerLevel level, BlockPos seed, Direction facing) {
        Direction right = facing.getCounterClockWise();
        Direction[] sides = connections(facing);
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        visited.add(seed);
        pending.add(seed);
        int minColumn = 0, maxColumn = 0, minY = seed.getY(), maxY = seed.getY();
        while (!pending.isEmpty()) {
            BlockPos pos = pending.remove();
            int column = (pos.getX() - seed.getX()) * right.getStepX()
                + (pos.getZ() - seed.getZ()) * right.getStepZ();
            minColumn = Math.min(minColumn, column);
            maxColumn = Math.max(maxColumn, column);
            minY = Math.min(minY, pos.getY());
            maxY = Math.max(maxY, pos.getY());
            for (Direction side : sides) {
                BlockPos neighbor = pos.relative(side);
                if (matches(level, neighbor, facing) && visited.add(neighbor)) {
                    if (visited.size() > TradePointScreenSize.MAX_AREA) return;
                    pending.add(neighbor);
                }
            }
        }

        TradePointScreenSize size = sizeOf(maxColumn - minColumn + 1, maxY - minY + 1);
        if (size == null || visited.size() != size.area()) return;
        BlockPos anchor = seed.relative(right, minColumn).above(minY - seed.getY());
        Set<String> generatedInstances = new HashSet<>();
        for (BlockPos pos : visited) {
            String generatedId = level.getBlockEntity(pos) instanceof TradePointDisplayPanelBlockEntity panel
                ? panel.generatedInstanceId() : "";
            if (!generatedId.isBlank()) generatedInstances.add(generatedId);
            if (pos.equals(anchor)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getValue(CONTROLLER)) dismantle(level, pos, state);
            else if (!generatedId.isBlank()) removePanelEntity(level, pos);
        }
        BlockState anchorState = level.getBlockState(anchor);
        if (!anchorState.getValue(CONTROLLER)) {
            level.setBlock(anchor, anchorState.setValue(CONTROLLER, true), Block.UPDATE_CLIENTS);
        }
        if (level.getBlockEntity(anchor) instanceof TradePointDisplayPanelBlockEntity panel) {
            panel.finishAssembly(size, generatedInstances.size() == 1 ? generatedInstances.iterator().next() : "");
        }
    }

    public static void dismantle(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof TradePointDisplayPanelBlockEntity panel) {
            TradePointTerminalBindingService.removeLoadedTerminal(panel);
        }
        level.setBlock(pos, state.setValue(CONTROLLER, false), Block.UPDATE_CLIENTS);
        removePanelEntity(level, pos);
    }

    private static void removePanelEntity(ServerLevel level, BlockPos pos) {
        level.removeBlockEntity(pos);
        level.blockEntityChanged(pos);
    }

    public static BlockPos findController(ServerLevel level, BlockPos clicked, BlockState state) {
        if (!(state.getBlock() instanceof TradePointDisplayPanelBlock block)) return null;
        Direction facing = state.getValue(FACING);
        for (int row = 0; row < TradePointScreenSize.MAX_HEIGHT; row++) {
            for (int column = 0; column < TradePointScreenSize.MAX_WIDTH; column++) {
                BlockPos candidate = clicked.relative(facing.getClockWise(), column).below(row);
                if (!block.matches(level, candidate, facing) || !level.getBlockState(candidate).getValue(CONTROLLER)) continue;
                if (level.getBlockEntity(candidate) instanceof TradePointDisplayPanelBlockEntity panel
                    && panel.size() != null && column < panel.size().width() && row < panel.size().height()
                    && panel.size().isLoaded(level, candidate, facing)
                    && panel.size().isIntact(level, candidate, facing, block)) return candidate;
            }
        }
        return null;
    }

    public boolean matches(ServerLevel level, BlockPos pos, Direction facing) {
        if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(this) && state.getValue(FACING) == facing;
    }

    public TradePointScreenSize sizeOf(int width, int height) {
        TradePointScreenSize size = TradePointScreenSize.of(width, height);
        return size != null && kind.sizes.contains(size) ? size : null;
    }

    private static Direction[] connections(Direction facing) {
        return new Direction[]{Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise()};
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CONTROLLER) ? createPanelEntity(pos, state) : null;
    }

    private TradePointDisplayPanelBlockEntity createPanelEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case PROSPERITY -> new TradePointProsperityPanelBlockEntity(pos, state);
            case COMMODITY -> new TradePointCommodityPanelBlockEntity(pos, state);
        };
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        if (level.isClientSide || !state.getValue(CONTROLLER)) return null;
        return switch (kind) {
            case PROSPERITY -> createTickerHelper(type, ModBlockEntities.TRADE_POINT_PROSPERITY_PANEL.get(),
                TradePointDisplayPanelBlockEntity::serverTick);
            case COMMODITY -> createTickerHelper(type, ModBlockEntities.TRADE_POINT_COMMODITY_PANEL.get(),
                TradePointDisplayPanelBlockEntity::serverTick);
        };
    }

    public enum Kind {
        PROSPERITY(Set.of(TradePointScreenSize.SMALL, TradePointScreenSize.MEDIUM, TradePointScreenSize.LARGE)),
        COMMODITY(Set.of(TradePointScreenSize.COMMODITY_SMALL, TradePointScreenSize.COMMODITY_LARGE));

        private final Set<TradePointScreenSize> sizes;

        Kind(Set<TradePointScreenSize> sizes) {
            this.sizes = sizes;
        }
    }
}
