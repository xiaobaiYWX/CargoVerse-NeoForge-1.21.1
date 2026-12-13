package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Freestanding network endpoint: terminal/storage behind SOUTH, tunnel through NORTH. */
public final class LogisticsTunnelEntranceBlock extends BaseEntityBlock implements IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty BOUND = BooleanProperty.create("bound");
    public LogisticsTunnelEntranceBlock() {
        super(Properties.of().strength(3, 1200).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BOUND, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(ignored -> new LogisticsTunnelEntranceBlock());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, BOUND);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var face=context.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face:context.getHorizontalDirection().getOpposite());
    }
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        var frequency=cn.or15.cargoverse.item.LogisticsTunnelEntranceItem.frequency(stack);
        if(!level.isClientSide&&frequency!=null&&level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity entrance)entrance.configure(frequency);
    }
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,BlockState state,Level level,BlockPos pos,
        net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit) {
        return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }
    @Override public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.LOGISTICS_TUNNEL_ENTRANCE.get(), (l, p, s, be) -> be.tick());
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block block, BlockPos neighbor, boolean moving) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) server.scheduleTick(pos, this, 1);
    }
    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity entrance) entrance.refreshConnection();
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
    private static final java.util.Map<Direction,VoxelShape> SHAPES=shapes();
    private static java.util.Map<Direction,VoxelShape> shapes(){
        var result=new java.util.EnumMap<Direction,VoxelShape>(Direction.class);
        double[][] boxes={{0,0,12,16,16,16},{0,0,0,16,5,12},{0,5,0,2,16,12},{14,5,0,16,16,12},{4,5,0,6,6,12},{10,5,0,12,6,12},{2,14,0,14,16,2}};
        for(var facing:Direction.values()){
            var shape=net.minecraft.world.phys.shapes.Shapes.empty();
            for(var b:boxes){double[] a=rotatePoint(facing,b[0],b[1],b[2]),c=rotatePoint(facing,b[3],b[4],b[5]);shape=net.minecraft.world.phys.shapes.Shapes.or(shape,box(Math.min(a[0],c[0]),Math.min(a[1],c[1]),Math.min(a[2],c[2]),Math.max(a[0],c[0]),Math.max(a[1],c[1]),Math.max(a[2],c[2])));}
            result.put(facing,shape.optimize());
        }return result;
    }
    private static double[] rotatePoint(Direction d,double x,double y,double z){return switch(d){case SOUTH->new double[]{16-x,y,16-z};case EAST->new double[]{16-z,y,x};case WEST->new double[]{z,y,16-x};case UP->new double[]{x,16-z,y};case DOWN->new double[]{x,z,16-y};default->new double[]{x,y,z};};}
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogisticsTunnelEntranceBlockEntity(pos, state);
    }
    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
        super.onPlace(state,level,pos,old,moving);
        if(old.is(this)&&old.getValue(FACING)!=state.getValue(FACING)&&level instanceof net.minecraft.server.level.ServerLevel server)
            cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork.get(server).changed(server,pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity receiver) receiver.removed();
        super.onRemove(state, level, pos, replacement, moving);
    }
}
