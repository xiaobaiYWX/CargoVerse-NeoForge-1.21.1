package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import cn.or15.cargoverse.blockentity.FreightMagnetBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public final class FreightElectromagnetBlock extends SixWayFacingBlock {
    public static final EnumProperty<MagnetState> MAGNET_STATE = EnumProperty.create("magnet_state", MagnetState.class);

    public FreightElectromagnetBlock() {
        super(Properties.of()
            .mapColor(MapColor.METAL)
            .strength(4.0F, 15.0F)
            .sound(SoundType.METAL)
            .noOcclusion());
        this.registerDefaultState(this.defaultBlockState().setValue(MAGNET_STATE, MagnetState.OFF));
    }

    @Override
    protected MapCodec<? extends FreightElectromagnetBlock> codec() {
        return simpleCodec(properties -> new FreightElectromagnetBlock());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FreightMagnetBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.FREIGHT_MAGNET.get()) return null;
        return (tickerLevel, pos, tickerState, blockEntity) ->
            FreightMagnetBlockEntity.serverTick(tickerLevel, pos, tickerState, (FreightMagnetBlockEntity) blockEntity);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide) updateRedstone(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block neighbor,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (!level.isClientSide) updateRedstone(level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MAGNET_STATE);
    }

    private static void updateRedstone(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FreightMagnetBlockEntity magnet) {
            magnet.handleRedstoneSignalChange();
        }
    }

    public enum MagnetState implements StringRepresentable {
        OFF("off"), SEARCHING("searching"), CONNECTED("connected");

        private final String serializedName;

        MagnetState(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }
}
