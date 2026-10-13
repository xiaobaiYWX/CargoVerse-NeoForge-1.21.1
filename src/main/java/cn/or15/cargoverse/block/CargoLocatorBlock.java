package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.network.OpenCargoLocatorAdminScreenPacket;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/** Visible locator block whose configuration is available only in admin mode. */
public final class CargoLocatorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    private final CargoLocatorType locatorType;

    public CargoLocatorBlock(CargoLocatorType locatorType) {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F)
            .sound(SoundType.METAL).noOcclusion());
        this.locatorType = locatorType;
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH));
    }

    public CargoLocatorType locatorType() {
        return this.locatorType;
    }

    @Override
    protected MapCodec<? extends CargoLocatorBlock> codec() {
        return simpleCodec(properties -> new CargoLocatorBlock(this.locatorType));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING,
            BlockPlacementFacing.horizontalFacingPlayer(context));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level,
                                                BlockPos pos, Player player,
                                                BlockHitResult hit) {
        return openAdmin(level, pos, player)
            ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               Level level, BlockPos pos,
                                               Player player,
                                               InteractionHand hand,
                                               BlockHitResult hit) {
        return openAdmin(level, pos, player)
            ? ItemInteractionResult.sidedSuccess(level.isClientSide)
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static boolean openAdmin(Level level, BlockPos pos, Player player) {
        if (level.isClientSide) return true;
        if (!(player instanceof ServerPlayer serverPlayer)
            || !CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel())
                .isEnabled(serverPlayer.getUUID())
            || !(level.getBlockEntity(pos) instanceof CargoLocatorBlockEntity point)) {
            return false;
        }
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenCargoLocatorAdminScreenPacket(pos, point.locatorType(),
                point.locatorId(), point.offsetX(), point.offsetY(),
                point.offsetZ(), point.widthX(), point.widthY(), point.widthZ()));
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && level.getBlockEntity(pos) instanceof CargoLocatorBlockEntity point) {
            point.unregister();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModBlockEntities.CARGO_LOCATOR.get().create(pos, state);
    }
}
