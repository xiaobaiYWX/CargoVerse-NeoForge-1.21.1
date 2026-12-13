package cn.or15.cargoverse.block;

import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork;
import cn.or15.cargoverse.playertrade.PlayerTradeTunnelConnections;
import cn.or15.cargoverse.playertrade.PlayerTradeTunnelShape;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rail-like inclines and planar junctions share valid-layout states, not a Cartesian product of independent flags. */
public final class PlayerTradeLogisticsTunnelBlock extends Block implements IWrenchable {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final EnumProperty<PlayerTradeTunnelShape> SHAPE = EnumProperty.create("shape", PlayerTradeTunnelShape.class);
    public PlayerTradeLogisticsTunnelBlock() {
        super(Properties.of().strength(2).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(SHAPE, PlayerTradeTunnelShape.ISOLATED_Z));
    }
    @Override protected MapCodec<? extends Block> codec() { return simpleCodec(ignored -> new PlayerTradeLogisticsTunnelBlock()); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SHAPE, ACTIVE); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var below = PlayerTradeTunnelConnections.at(context.getLevel(), context.getClickedPos().below());
        if (below != null && below.kind() == PlayerTradeTunnelShape.Kind.RAMP) return null;
        var initial = PlayerTradeTunnelShape.planar(0, context.getHorizontalDirection().getAxis());
        return defaultBlockState().setValue(SHAPE, PlayerTradeTunnelConnections.calculate(context.getLevel(), context.getClickedPos(), initial));
    }
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    private void schedule(LevelAccessor level, BlockPos pos) {
        if (level instanceof ServerLevel server) for (var neighbor : PlayerTradeTunnelConnections.affected(pos))
            if (PlayerTradeTunnelConnections.loaded(server, neighbor) && server.getBlockState(neighbor).is(this)) server.scheduleTick(neighbor, this, 1);
    }
    /** Tick-only recheck of ready palette sections. Never call from ChunkEvent.Load. */
    public static void refreshLoadedChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk) {
        var sections = chunk.getSections();
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            var section = sections[sectionIndex];
            if (!section.maybeHas(state -> state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock)) continue;
            int bottom = level.getMinBuildHeight() + sectionIndex * 16;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (section.getBlockState(x, y, z).getBlock() instanceof PlayerTradeLogisticsTunnelBlock block) {
                    var pos=new BlockPos(chunk.getPos().getMinBlockX()+x,bottom+y,chunk.getPos().getMinBlockZ()+z);
                    block.schedule(level,pos);
                    if(section.getBlockState(x,y,z).getValue(ACTIVE))PlayerTradeLogisticsNetwork.get(level).refreshVisual(pos);
                }
        }
    }
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
        LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        schedule(level, pos);
        if (level instanceof ServerLevel server) {
            var network = PlayerTradeLogisticsNetwork.get(server);
            if (direction == Direction.UP && state.getValue(SHAPE).kind() == PlayerTradeTunnelShape.Kind.RAMP
                || PlayerTradeTunnelConnections.calculate(server, pos, state.getValue(SHAPE)) != state.getValue(SHAPE)
)
                network.changed(server, pos);
        }
        return state;
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var next = PlayerTradeTunnelConnections.calculate(level, pos, state.getValue(SHAPE));
        if (next == state.getValue(SHAPE)) return;
        level.setBlock(pos, state.setValue(SHAPE, next), Block.UPDATE_ALL);
        PlayerTradeLogisticsNetwork.get(level).changed(level, pos);
        schedule(level, pos);
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this) && level instanceof ServerLevel server) {
            var network = PlayerTradeLogisticsNetwork.get(server);
            schedule(server, pos); network.changed(server, pos);
        }
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!replacement.is(this) && level instanceof ServerLevel server) {
            var network = PlayerTradeLogisticsNetwork.get(server);
            schedule(server, pos); network.changed(server, pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
    private static final VoxelShape[] SHAPES = createShapes();
    private static VoxelShape[] createShapes() {
        var shapes = new VoxelShape[PlayerTradeTunnelShape.values().length];
        for (var layout : PlayerTradeTunnelShape.values()) {
            VoxelShape shape;
            if (layout.kind() == PlayerTradeTunnelShape.Kind.RAMP) {
                // Eight short steps approximate the 45-degree export, including its raised frame.
                shape = Shapes.empty();
                for (int step = 0; step < 8; step++) shape = Shapes.or(shape, rotateBox(layout.uphill(),
                    1.9, 2 * step, 2 * step, 14.1, 2 * step + 13, 2 * step + 2));
            } else {
                shape = box(2, 0, 2, 14, 15, 14);
                int connectedPorts = layout.renderMask();
                int ports = connectedPorts;
                if (ports == 0) ports = layout.axis() == Direction.Axis.Z ? 5 : 10;
                else if (Integer.bitCount(ports) == 1) for (var d : Direction.Plane.HORIZONTAL)
                    if ((ports & PlayerTradeTunnelShape.bit(d)) != 0) { ports |= PlayerTradeTunnelShape.bit(d.getOpposite()); break; }
                for (var d : Direction.Plane.HORIZONTAL) if ((ports & PlayerTradeTunnelShape.bit(d)) != 0) {
                    boolean connected = (connectedPorts & PlayerTradeTunnelShape.bit(d)) != 0;
                    shape = Shapes.or(shape, rotateBox(d, connected ? 2 : 0, 0, 14, connected ? 14 : 16, connected ? 15 : 16, 16));
                }
            }
            shapes[layout.ordinal()] = shape.optimize();
        }
        return shapes;
    }
    /** Rotation of the south-facing reference geometry around block center. */
    private static VoxelShape rotateBox(Direction direction, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (direction) {
            case SOUTH -> box(x0, y0, z0, x1, y1, z1);
            case NORTH -> box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            case WEST -> box(16 - z1, y0, x0, 16 - z0, y1, x1);
            default -> throw new IllegalArgumentException("Vertical tunnel");
        };
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SHAPE).ordinal()];
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(SHAPE, state.getValue(SHAPE).rotate(rotation)); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(SHAPE, state.getValue(SHAPE).mirror(mirror)); }
}
