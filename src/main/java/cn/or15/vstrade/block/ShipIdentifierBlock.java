package cn.or15.vstrade.block;

import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.trade.TradeBuybackHelper;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public class ShipIdentifierBlock extends AbstractShipSensorBlock {
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ShipIdentifierBlock() {
        super();
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends AbstractShipSensorBlock> codec() {
        return simpleCodec(properties -> new ShipIdentifierBlock());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModBlockEntities.SELL_TERMINAL.get().create(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof ShipIdentifierBlockEntity sensor)) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            openMenu(serverPlayer, sensor);
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    public static void openMenu(ServerPlayer serverPlayer, ShipIdentifierBlockEntity sensor) {
        sensor.scanNearbyShips(serverPlayer.serverLevel());
        sensor.markUpdated();
        List<ShipIdentifierMenu.BuybackPreviewEntry> previewEntries = TradeBuybackHelper.buildPreviewEntries(serverPlayer, sensor);
        serverPlayer.openMenu(sensor, buf -> ShipIdentifierMenu.writeSnapshot(
            buf,
            sensor.getBlockPos(),
            sensor.getTradePointId(),
            sensor.getScanOffsetX(),
            sensor.getScanOffsetY(),
            sensor.getScanOffsetZ(),
            sensor.getScanWidthX(),
            sensor.getScanWidthY(),
            sensor.getScanWidthZ(),
            previewEntries,
            CargoDefinitionSelection.buildCargoDefinitionStructurePreviews(
                serverPlayer.serverLevel(),
                previewEntries.stream().map(ShipIdentifierMenu.BuybackPreviewEntry::cargoDefinitionId).toList(),
                previewEntries.stream().collect(java.util.stream.Collectors.toMap(
                    ShipIdentifierMenu.BuybackPreviewEntry::cargoDefinitionId,
                    ShipIdentifierMenu.BuybackPreviewEntry::cargoType,
                    (first, ignored) -> first,
                    java.util.LinkedHashMap::new
                ))
            ),
            sensor.acceptedCargoTypes(),
            CaroverseAdminModeSavedData.get(serverPlayer.serverLevel()).isEnabled(serverPlayer.getUUID())
        ));
    }
}

