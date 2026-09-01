package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.blockentity.CargoHandlingTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class TradePointStructureGenerationBridge {
    private static final String UUID_DOMAIN = "cargoverse:generated_trade_point";

    private TradePointStructureGenerationBridge() {
    }

    public static void afterChunkPlaced(
        StructureStart start,
        WorldGenLevel level,
        BoundingBox chunkBox
    ) {
        if (start == null || level == null || chunkBox == null || !start.isValid()) {
            return;
        }
        ResourceLocation structureId = level.registryAccess()
            .registryOrThrow(Registries.STRUCTURE)
            .getKey(start.getStructure());
        TradePointStructureBindingReloadListener bindings =
            TradePointStructureBindingReloadListener.INSTANCE;
        if (structureId == null || !bindings.contains(structureId)) {
            return;
        }

        ServerLevel serverLevel = level.getLevel();
        ResourceLocation dimensionId = serverLevel.dimension().location();
        BoundingBox firstPieceBox = start.getPieces().getFirst().getBoundingBox();
        long selectionSeed = level.getSeed()
            ^ start.getChunkPos().toLong()
            ^ firstPieceBox.getCenter().asLong()
            ^ ((long) structureId.hashCode() << 32);
        ResourceLocation definitionId = bindings.selectDefinition(
            structureId,
            RandomSource.create(selectionSeed)
        );
        String instanceId = deterministicInstanceId(
            level.getSeed(),
            dimensionId,
            structureId,
            start,
            firstPieceBox
        );

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos mainTerminalPos = null;
        Set<Long> visited = new HashSet<>();
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox pieceBox = piece.getBoundingBox();
            if (!pieceBox.intersects(chunkBox)) {
                continue;
            }
            int minX = Math.max(chunkBox.minX(), pieceBox.minX());
            int minY = Math.max(chunkBox.minY(), pieceBox.minY());
            int minZ = Math.max(chunkBox.minZ(), pieceBox.minZ());
            int maxX = Math.min(chunkBox.maxX(), pieceBox.maxX());
            int maxY = Math.min(chunkBox.maxY(), pieceBox.maxY());
            int maxZ = Math.min(chunkBox.maxZ(), pieceBox.maxZ());
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        cursor.set(x, y, z);
                        if (!visited.add(cursor.asLong())) {
                            continue;
                        }
                        BlockEntity blockEntity = level.getBlockEntity(cursor);
                        if (blockEntity instanceof TradePointRegistrationAnchor terminal) {
                            terminal.bindGeneratedTradePoint(instanceId, definitionId.toString());
                            mainTerminalPos = cursor.immutable();
                        } else if (blockEntity instanceof CargoSpawnerBlockEntity terminal) {
                            terminal.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof ShipIdentifierBlockEntity terminal) {
                            terminal.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof ShopTerminalBlockEntity terminal) {
                            terminal.bindGeneratedTradePoint(instanceId, definitionId.toString());
                        } else if (blockEntity instanceof CargoHandlingTerminalBlockEntity terminal) {
                            terminal.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof ProductionLineTerminalBlockEntity terminal) {
                            terminal.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof WarehouseInformationCabinetBlockEntity cabinet) {
                            cabinet.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof ContainerLoaderBlockEntity loader) {
                            loader.bindGeneratedTradePoint(instanceId);
                        } else if (blockEntity instanceof CargoUnloaderBlockEntity unloader) {
                            unloader.bindGeneratedTradePoint(instanceId);
                        }
                    }
                }
            }
        }

        BlockPos origin = new BlockPos(
            firstPieceBox.minX(),
            firstPieceBox.minY(),
            firstPieceBox.minZ()
        );
        BlockPos capturedMainTerminalPos = mainTerminalPos;
        serverLevel.getServer().execute(() -> {
            TradePointStructureInstanceSavedData data =
                TradePointStructureInstanceSavedData.get(serverLevel);
            data.register(
                instanceId,
                definitionId.toString(),
                structureId.toString(),
                dimensionId.toString(),
                origin
            );
            if (capturedMainTerminalPos != null) {
                data.setMainTerminal(instanceId, capturedMainTerminalPos);
            }
        });
    }

    private static String deterministicInstanceId(
        long worldSeed,
        ResourceLocation dimensionId,
        ResourceLocation structureId,
        StructureStart start,
        BoundingBox firstPieceBox
    ) {
        String key = UUID_DOMAIN + '|'
            + worldSeed + '|'
            + dimensionId + '|'
            + structureId + '|'
            + start.getChunkPos().x + '|'
            + start.getChunkPos().z + '|'
            + firstPieceBox.minX() + '|'
            + firstPieceBox.minY() + '|'
            + firstPieceBox.minZ();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
