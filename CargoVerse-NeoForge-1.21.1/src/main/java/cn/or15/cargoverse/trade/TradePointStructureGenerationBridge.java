package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
        List<BlockPos> boundTerminals = new ArrayList<>();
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
                        var state = level.getBlockState(cursor);
                        if (!state.hasBlockEntity()) continue;
                        if (state.getBlock() instanceof TradePointDisplayPanelBlock panel) {
                            panel.stageStructurePanel(level, cursor.immutable(), state, instanceId);
                            continue;
                        }
                        BlockEntity blockEntity = level.getBlockEntity(cursor);
                        if (blockEntity instanceof TradePointRegistrationAnchor anchor) {
                            anchor.bindTradePointRegistration(instanceId,
                                definitionId.toString());
                            if (instanceId.equals(anchor.effectiveTradePointId())) {
                                mainTerminalPos = cursor.immutable();
                                level.getChunk(cursor).setUnsaved(true);
                            }
                        } else if (blockEntity instanceof TradePointInstanceBindingTarget target) {
                            if (TradePointTerminalBindingService.initializeGenerated(blockEntity, instanceId))
                                level.getChunk(cursor).setUnsaved(true);
                            if (instanceId.equals(target.boundTradePointInstanceId())) boundTerminals.add(cursor.immutable());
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
            var economy = TradePointEconomySavedData.get(serverLevel);
            for (BlockPos terminal : boundTerminals) {
                var chunk = serverLevel.getChunkSource().getChunkNow(terminal.getX() >> 4, terminal.getZ() >> 4);
                if (chunk == null || (chunk.getBlockEntity(terminal) instanceof TradePointInstanceBindingTarget target
                    && instanceId.equals(target.boundTradePointInstanceId()))) economy.addTerminal(instanceId, terminal);
            }
            if (capturedMainTerminalPos != null) {
                data.setMainTerminal(instanceId, capturedMainTerminalPos);
                var registered = economy.registrationFor(instanceId);
                if (registered != null) data.updateDefinition(instanceId, registered.definitionId());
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
