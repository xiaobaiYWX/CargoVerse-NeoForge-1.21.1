package cn.or15.cargoverse.block;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class CargoSpawnerBlock extends BaseEntityBlock {
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CargoSpawnerBlock() {
        super(Properties.of()
            .strength(-1.0F, 3600000.0F)
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new CargoSpawnerBlock());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof CargoSpawnerBlockEntity spawner && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(spawner, buf -> {
                buf.writeBlockPos(pos);
                buf.writeUtf(spawner.getTradePointId(), 64);
                List<String> displayedCargoDefinitionIds = level instanceof ServerLevel serverLevel
                    ? spawner.currentDisplayedCargoDefinitionIds()
                    : List.of();
                String displayedCargoDefinitionIdsRaw = CargoDefinitionSelection.serializeCargoDefinitionIds(
                    displayedCargoDefinitionIds.stream().map(spawner::displayedCargoDefinitionId).distinct().toList()
                );
                buf.writeUtf(displayedCargoDefinitionIdsRaw, 4096);
                CargoSpawnerMenu.writeStringList(buf, displayedCargoDefinitionIds);
                buf.writeVarInt(spawner.getDisplayCount());
                buf.writeUtf(spawner.getWeightsRaw(), 4096);
                buf.writeVarInt(spawner.getSpawnOffsetX());
                buf.writeVarInt(spawner.getSpawnOffsetY());
                buf.writeVarInt(spawner.getSpawnOffsetZ());
                int licenseExperience = level instanceof ServerLevel serverLevel
                    ? CargoShippingLicenseSavedData.get(serverLevel).getExperience(serverPlayer.getUUID())
                    : 0;
                buf.writeUtf(CargoShippingLicense.progress(licenseExperience).currentLevel(), 16);
                buf.writeVarInt(level instanceof ServerLevel serverLevel
                    ? (int) TradePointProgressionService.currentProsperity(serverLevel, spawner.getTradePointId()) : 0);
                CargoSpawnerMenu.writePricePreviewMap(
                    buf,
                    level instanceof ServerLevel serverLevel
                        ? CargoDefinitionSelection.buildSaleSlotPricePreviews(serverLevel, spawner, displayedCargoDefinitionIds)
                        : java.util.Map.of()
                );
                CargoSpawnerMenu.writeCargoTypeMap(buf, spawner.currentDisplayedCargoTypes());
                Map<String, Integer> remainingStocks = new LinkedHashMap<>();
                for (String cargoDefinitionId : displayedCargoDefinitionIds) {
                    remainingStocks.put(cargoDefinitionId, spawner.displayRemainingStock(cargoDefinitionId));
                }
                CargoSpawnerMenu.writeStockMap(buf, remainingStocks);
                CargoSpawnerMenu.writeIntMap(buf, spawner.currentRequiredProsperity());
                CargoSpawnerMenu.writePreviewMap(
                    buf,
                    level instanceof ServerLevel serverLevel
                        ? CargoDefinitionSelection.buildCargoDefinitionStructurePreviews(serverLevel, displayedCargoDefinitionIds, spawner.currentDisplayedCargoTypes())
                        : java.util.Map.of()
                );
                CargoSpawnerMenu.writeCargoSnapshotMap(
                    buf,
                    level instanceof ServerLevel serverLevel
                        ? CargoDefinitionSelection.buildCargoDisplaySnapshots(serverLevel, displayedCargoDefinitionIds, spawner.currentDisplayedCargoTypes())
                        : java.util.Map.of()
                );
                CargoSpawnerMenu.writeStringList(buf, spawner.sellableCargoTypes());
                buf.writeBoolean(level instanceof ServerLevel serverLevel
                    && CargoVerseAdminModeSavedData.get(serverLevel).isEnabled(serverPlayer.getUUID()));
            });
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0.0F;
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
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoSpawnerBlockEntity(pos, state);
    }
}
