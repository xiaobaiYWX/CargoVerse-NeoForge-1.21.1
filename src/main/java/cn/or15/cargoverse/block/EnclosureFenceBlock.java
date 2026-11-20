package cn.or15.cargoverse.block;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Only this fence and enclosure cores participate in the horizontal boundary graph. */
public final class EnclosureFenceBlock extends FenceBlock {
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty MARKINGS =
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("markings",0,15);
    public EnclosureFenceBlock() {
        super(Properties.ofFullCopy(Blocks.OAK_FENCE));
        registerDefaultState(defaultBlockState().setValue(MARKINGS,0));
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);builder.add(MARKINGS);
    }
    public static int markingBit(net.minecraft.core.Direction direction) {
        return switch(direction) { case NORTH->1;case EAST->2;case SOUTH->4;case WEST->8;default->0; };
    }
    @Override public MapCodec<FenceBlock> codec() { return simpleCodec(ignored -> new EnclosureFenceBlock()); }
    @Override public boolean connectsTo(BlockState state,boolean sturdy,net.minecraft.core.Direction direction) {
        // FenceBlock already supplies the neighbour's outward face, not the fence's direction to it.
        return state.getBlock() instanceof EnclosureFenceBlock || EnclosureCoreBlock.fenceSocket(state,direction);
    }
    public static BlockState refreshConnections(ServerLevel level,BlockPos pos,BlockState state) {
        var fence=(EnclosureFenceBlock)state.getBlock();
        for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var neighbour=pos.relative(direction);
            if(!cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints.loaded(level,neighbour))continue;
            var other=level.getBlockState(neighbour);
            state=state.setValue(PROPERTY_BY_DIRECTION.get(direction),fence.connectsTo(other,false,direction.getOpposite()));
        }
        return state;
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this) && level instanceof ServerLevel server) {
            // Template copies must not carry an old enclosure's derived visual state.
            if(state.getValue(MARKINGS)!=0)level.setBlock(pos,state.setValue(MARKINGS,0),net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            EnclosureAreas.invalidate(server);
        }
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!replacement.is(this) && level instanceof ServerLevel server) EnclosureAreas.invalidate(server);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
