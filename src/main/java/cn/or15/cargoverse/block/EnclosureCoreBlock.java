package cn.or15.cargoverse.block;

import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import net.minecraft.world.entity.player.Player;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.WorldUiPart;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.shapes.*;
import java.util.*;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerPlayer;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;

/** Authored 3 x 3 x 2 terminal; only its two rear sockets participate in the boundary. */
public final class EnclosureCoreBlock extends BaseEntityBlock implements WorldUiPart {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public EnclosureCoreBlock() {
        super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.CONTROLLER));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(ignored -> new EnclosureCoreBlock()); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var facing = context.getHorizontalDirection().getOpposite();
        for (var part : Part.values()) {
            var target = part.position(context.getClickedPos(), facing);
            if (context.getLevel().isOutsideBuildHeight(target) || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target).canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING,facing);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if (!level.isClientSide && state.getValue(PART) == Part.CONTROLLER
            && placer instanceof Player player
            && level.getBlockEntity(pos) instanceof PlayerTradePointBoundComponent component) {
            component.recordPlacement(player.getUUID());
        }
        if (!level.isClientSide && state.getValue(PART)==Part.CONTROLLER) for (var part : Part.values())
            if (part!=Part.CONTROLLER) level.setBlock(part.position(pos,state.getValue(FACING)),state.setValue(PART,part),Block.UPDATE_ALL);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING,PART); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(PART)==Part.CONTROLLER ? ModBlockEntities.ENCLOSURE_CORE.get().create(pos,state) : null; }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this) && level instanceof ServerLevel server) {
            EnclosureAreas.invalidate(server); PlayerTradeLogisticsNetwork.get(server).changed(server, pos);
        }
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        var root = controllerPosition(pos,state);var facing=state.getValue(FACING);
        TerminalControllerLifecycle.removeTerminal(level,pos,state,replacement,PART,Part.CONTROLLER,List.of(Part.values()),
            part -> part.position(root,facing), () -> {
                if (level.getBlockEntity(root) instanceof EnclosureCoreBlockEntity core) core.unbind();
                if (level instanceof ServerLevel server) {
                    EnclosureAreas.invalidate(server);PlayerTradeLogisticsNetwork.get(server).changed(server,root);
                }
            });
        super.onRemove(state,level,pos,replacement,moving);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(PART)!=Part.CONTROLLER ? null
            : createTickerHelper(type,ModBlockEntities.ENCLOSURE_CORE.get(),EnclosureCoreBlockEntity::serverTick);
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return EnclosureCoreShapes.get(state.getValue(PART),state.getValue(FACING));
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
        Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer serverPlayer
            && PlayerTradeInventoryMenu.open(serverPlayer, level.getBlockEntity(controllerPosition(pos, state)))
            ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
    @Override public Optional<BlockPos> resolveWorldUiController(ServerLevel level,BlockPos pos,BlockState state) {
        var root=controllerPosition(pos,state);
        return isComplete(level,root,level.getBlockState(root)) ? Optional.of(root) : Optional.empty();
    }
    public static BlockPos controllerPosition(BlockPos pos,BlockState state) {
        var part=state.getValue(PART);var facing=state.getValue(FACING);
        return pos.relative(facing.getClockWise(),-part.x).below(part.y).relative(facing,part.z);
    }
    public static boolean isComplete(BlockGetter level,BlockPos root,BlockState state) {
        if (!(state.getBlock() instanceof EnclosureCoreBlock) || state.getValue(PART)!=Part.CONTROLLER) return false;
        for (var part:Part.values()) {
            var pos=part.position(root,state.getValue(FACING));
            if (level instanceof ServerLevel server && !cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints.loaded(server,pos)) return false;
            if (!level.getBlockState(pos).equals(state.setValue(PART,part))) return false;
        }
        return true;
    }
    /** Direction is outward from the core member to its external fence. */
    public static boolean fenceSocket(BlockState state,Direction outward) {
        if (!(state.getBlock() instanceof EnclosureCoreBlock)) return false;
        return state.getValue(PART)==Part.BOTTOM_BACK_LEFT && outward==state.getValue(FACING).getCounterClockWise()
            || state.getValue(PART)==Part.BOTTOM_BACK_RIGHT && outward==state.getValue(FACING).getClockWise();
    }
    /** The storage side of a separate tunnel entrance; never a direct tunnel-network port. */
    public static boolean storageSocket(BlockState state,Direction outward) {
        return state.getBlock() instanceof EnclosureCoreBlock && state.getValue(PART)==Part.BOTTOM_MIDDLE_LEFT
            && outward==state.getValue(FACING).getCounterClockWise();
    }
    public static BlockPos boundaryAnchor(BlockPos root,Direction facing) { return Part.BOTTOM_BACK_CENTER.position(root,facing); }
    public enum Part implements StringRepresentable {
        BOTTOM_FRONT_LEFT("bottom_front_left",-1,0,-1),
        BOTTOM_FRONT_CENTER("bottom_front_center",0,0,-1),
        BOTTOM_FRONT_RIGHT("bottom_front_right",1,0,-1),
        BOTTOM_MIDDLE_LEFT("bottom_middle_left",-1,0,0),
        CONTROLLER("controller",0,0,0),
        BOTTOM_MIDDLE_RIGHT("bottom_middle_right",1,0,0),
        BOTTOM_BACK_LEFT("bottom_back_left",-1,0,1),
        BOTTOM_BACK_CENTER("bottom_back_center",0,0,1),
        BOTTOM_BACK_RIGHT("bottom_back_right",1,0,1),
        TOP_FRONT_LEFT("top_front_left",-1,1,-1),
        TOP_FRONT_CENTER("top_front_center",0,1,-1),
        TOP_FRONT_RIGHT("top_front_right",1,1,-1),
        TOP_MIDDLE_LEFT("top_middle_left",-1,1,0),
        TOP_MIDDLE_CENTER("top_middle_center",0,1,0),
        TOP_MIDDLE_RIGHT("top_middle_right",1,1,0),
        TOP_BACK_LEFT("top_back_left",-1,1,1),
        TOP_BACK_CENTER("top_back_center",0,1,1),
        TOP_BACK_RIGHT("top_back_right",1,1,1);
        private final String name;
        final int x,y,z;
        Part(String name,int x,int y,int z) { this.name=name;this.x=x;this.y=y;this.z=z; }
        public BlockPos position(BlockPos root,Direction facing) { return root.relative(facing.getClockWise(),x).above(y).relative(facing,-z); }
        public boolean boundaryMember() { return y==0 && z==1; }
        @Override public String getSerializedName() { return name; }
    }
}
