package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;

/** Passive full-cube bumper. Shares mounting geometry, never rail capture or power behaviour. */
public final class CargoRailStopBlock extends Block implements IWrenchable {
    public CargoRailStopBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F)
            .sound(SoundType.METAL).noOcclusion().isRedstoneConductor((state, level, pos) -> false));
        registerDefaultState(stateDefinition.any().setValue(CargoRailBlock.AXIS, Direction.Axis.Z)
            .setValue(CargoRailBlock.FACING, Direction.UP));
    }

    @Override protected MapCodec<? extends CargoRailStopBlock> codec() {
        return simpleCodec(properties -> new CargoRailStopBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = CargoRailMount.placementFace(context);
        BlockState state = defaultBlockState().setValue(CargoRailBlock.FACING, face)
            .setValue(CargoRailBlock.AXIS, CargoRailMount.placementAxis(context, face));
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return CargoRailMount.canSurvive(state, level, pos);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == state.getValue(CargoRailBlock.FACING).getOpposite() && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return CargoRailMount.wrench(state, context);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return CargoRailMount.rotate(state, rotation);
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return CargoRailMount.mirror(state, mirror);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CargoRailBlock.AXIS, CargoRailBlock.FACING);
    }
    // Block defaults deliberately retain a full-cube selection and entity collision shape.
}
