package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.MassTrimBlockEntity;
import cn.or15.cargoverse.network.OpenMassTrimSettingsPacket;
import cn.or15.cargoverse.physics.MassTrimSettings;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The mapped mass lives in the state so Sable can compare both sides of a block change. */
public final class MassTrimBlock extends HorizontalDirectionalBlock implements EntityBlock, BlockSubLevelAssemblyListener {
    public static final IntegerProperty MASS = IntegerProperty.create("mass", 0, MassTrimSettings.MASS_LIMIT);

    public MassTrimBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3, 6).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MASS, 0));
    }

    @Override protected MapCodec<MassTrimBlock> codec() {
        return simpleCodec(properties -> new MassTrimBlock());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MASS);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(MASS, MassTrimSettings.DEFAULT.massAt(context.getLevel().getBestNeighborSignal(context.getClickedPos())));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MassTrimBlockEntity(pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (player.isSpectator() || !player.getAbilities().mayBuild || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof MassTrimBlockEntity trim) {
            PacketDistributor.sendToPlayer(serverPlayer,
                new OpenMassTrimSettingsPacket(GlobalPos.of(level.dimension(), pos), trim.settings()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) updateMass(state, level, pos);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (!level.isClientSide) updateMass(state, level, pos);
    }

    @Override public void afterMove(ServerLevel fromLevel, ServerLevel toLevel, BlockState state,
                                    BlockPos from, BlockPos to) {
        // Assembly places the state before restoring the block entity and its neighbors.
        toLevel.scheduleTick(to, this, 1);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        updateMass(state, level, pos);
    }

    public static void updateMass(BlockState state, Level level, BlockPos pos) {
        var mapping = level.getBlockEntity(pos) instanceof MassTrimBlockEntity trim
            ? trim.settings() : MassTrimSettings.DEFAULT;
        int mass = mapping.massAt(level.getBestNeighborSignal(pos));
        if (state.getValue(MASS) != mass) {
            // No signal output changes. The state change itself updates Sable mass, CoM and inertia.
            level.setBlock(pos, state.setValue(MASS, mass), Block.UPDATE_CLIENTS);
        }
    }

    @Override public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos,
            @Nullable Direction direction) {
        return true;
    }
}
