package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import cn.or15.cargoverse.blockentity.CargoRailTrolleyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;

/** Cargo-side trolley: static model with server-only straight-rail attachment. */
public final class CargoRailInterfaceBlock extends BaseEntityBlock implements IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

    public CargoRailInterfaceBlock() {
        super(Properties.of()
            .mapColor(MapColor.METAL)
            .strength(2.5F, 10.0F)
            .sound(SoundType.METAL)
            .noOcclusion());
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.UP)
            .setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected MapCodec<? extends CargoRailInterfaceBlock> codec() {
        return simpleCodec(properties -> new CargoRailInterfaceBlock());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoRailTrolleyBlockEntity(pos, state);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof CargoRailTrolleyBlockEntity trolley)
            trolley.remember(null);
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState()
            .setValue(FACING, face)
            .setValue(AXIS, CargoRailMount.placementAxis(context, face));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return CargoRailMount.wrench(state, context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return CargoRailMount.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return CargoRailMount.mirror(state, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AXIS);
    }

}
