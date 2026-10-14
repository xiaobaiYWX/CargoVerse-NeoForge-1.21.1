package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import cn.or15.cargoverse.trade.TradePointStructureBindingReloadListener;
import cn.or15.cargoverse.trade.TradePointStructureInstanceSavedData;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Discovers a structure only after an individual player enters one of its pieces. */
public final class TradeMapStructureDiscovery {
    // Matches ServerPlayer's vanilla CriteriaTriggers.LOCATION cadence.
    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final Map<UUID, Set<String>> ACTIVE_STRUCTURES =
        new ConcurrentHashMap<>();
    private static final Map<UUID, Set<String>> ACTIVE_TRADE_POINTS =
        new ConcurrentHashMap<>();
    private static final Map<UUID, CheckedPosition> LAST_CHECKED =
        new ConcurrentHashMap<>();

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.tickCount % CHECK_INTERVAL_TICKS != 0) continue;

            ServerLevel level = player.serverLevel();
            BlockPos position = player.blockPosition();
            CheckedPosition checked = new CheckedPosition(level.dimension().location(),
                position.asLong());
            if (checked.equals(LAST_CHECKED.put(player.getUUID(), checked))) continue;
            discoverAt(player, level, position);
        }
    }

    private static void discoverAt(ServerPlayer player, ServerLevel level,
                                   BlockPos position) {
        Registry<Structure> registry = level.registryAccess()
            .registryOrThrow(Registries.STRUCTURE);
        List<TradeMapStructureMarkersPacket.Entry> discovered = new ArrayList<>();
        List<TradeMapTradePointMarkersPacket.Entry> discoveredTradePoints =
            new ArrayList<>();
        Set<String> previousStructures = ACTIVE_STRUCTURES.getOrDefault(
            player.getUUID(), Set.of());
        Set<String> previousTradePoints = ACTIVE_TRADE_POINTS.getOrDefault(
            player.getUUID(), Set.of());
        Set<String> seenStructures = new HashSet<>();
        Set<String> seenTradePoints = new HashSet<>();

        for (Structure structure :
            level.structureManager().getAllStructuresAt(position).keySet()) {
            ResourceLocation structureId = registry.getKey(structure);
            if (structureId == null) continue;
            if (TradePointStructureBindingReloadListener.INSTANCE.contains(structureId)) {
                StructureStart start = level.structureManager()
                    .getStructureWithPieceAt(position, structure);
                addTradePoint(player, level, structureId, start, previousTradePoints,
                    seenTradePoints, discoveredTradePoints);
                continue;
            }
            Holder<Structure> holder = registry.getHolder(ResourceKey.create(
                Registries.STRUCTURE, structureId)).orElse(null);
            TradeMapStructureMarkerRules.Resolution resolution =
                TradeMapStructureMarkerRules.INSTANCE.resolve(structureId, holder);
            if (!resolution.visible()) continue;

            // This is the same piece-level containment query used by vanilla
            // LocationPredicate for advancements such as entering a fortress.
            StructureStart start = level.structureManager()
                .getStructureWithPieceAt(position, structure);
            add(player, level, structureId, resolution.iconSet(), resolution.displayName(),
                start, previousStructures, seenStructures, discovered);
        }
        ACTIVE_STRUCTURES.put(player.getUUID(), Set.copyOf(seenStructures));
        ACTIVE_TRADE_POINTS.put(player.getUUID(), Set.copyOf(seenTradePoints));
        if (!discovered.isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                new TradeMapStructureMarkersPacket(discovered));
        }
        if (!discoveredTradePoints.isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                new TradeMapTradePointMarkersPacket(discoveredTradePoints));
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID playerId = event.getEntity().getUUID();
        ACTIVE_STRUCTURES.remove(playerId);
        ACTIVE_TRADE_POINTS.remove(playerId);
        LAST_CHECKED.remove(playerId);
    }

    private static void add(ServerPlayer player, ServerLevel level,
                            ResourceLocation structureId,
                            ResourceLocation iconSet, String displayName,
                            StructureStart start,
                            Set<String> previouslyActive,
                            Set<String> seenAtPosition,
                            List<TradeMapStructureMarkersPacket.Entry> output) {
        if (start == null || !start.isValid()) return;
        ResourceLocation dimension = level.dimension().location();
        String instanceId = dimension + "|" + structureId + "|"
            + start.getChunkPos().x + "|" + start.getChunkPos().z;
        if (!seenAtPosition.add(instanceId) || previouslyActive.contains(instanceId)) return;
        BoundingBox bounds = start.getBoundingBox();
        TradeMapSharedMarkerSavedData.StructureMarker candidate =
            new TradeMapSharedMarkerSavedData.StructureMarker(instanceId, dimension,
                structureId, iconSet, displayName, bounds.getCenter(),
                bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ(),
                new TradeMapDiscoveryInfo(player.getGameProfile().getName(),
                    System.currentTimeMillis()));
        TradeMapSharedMarkerSavedData.StructureRegistration registration =
            TradeMapSharedMarkerSavedData.get(level.getServer())
                .discoverStructure(candidate);
        // The global row supplies the authoritative first discoverer/date,
        // but only this player learns the marker by entering the structure.
        output.add(TradeMapSharedMarkerSync.structureEntry(
            registration.marker(), true));
    }

    private TradeMapStructureDiscovery() {
    }

    private static void addTradePoint(ServerPlayer player, ServerLevel level,
                                      ResourceLocation structureId,
                                      StructureStart start,
                                      Set<String> previouslyActive,
                                      Set<String> seenAtPosition,
                                      List<TradeMapTradePointMarkersPacket.Entry> output) {
        if (start == null || !start.isValid() || start.getPieces().isEmpty()) return;
        ResourceLocation dimension = level.dimension().location();
        BoundingBox firstPiece = start.getPieces().getFirst().getBoundingBox();
        BlockPos origin = new BlockPos(firstPiece.minX(), firstPiece.minY(),
            firstPiece.minZ());
        TradePointStructureInstanceSavedData.Instance instance =
            TradePointStructureInstanceSavedData.get(level).find(
                structureId.toString(), dimension.toString(), origin);
        if (instance == null || instance.instanceId().isBlank()) {
            return;
        }
        if (!seenAtPosition.add(instance.instanceId())
            || previouslyActive.contains(instance.instanceId())) return;

        TradePointDefinition definition = TradePointDefinitionReloadListener.INSTANCE
            .get(instance.definitionId());
        int prosperity = Math.max(0, Math.min(5, (int) Math.floor(
            TradePointProgressionService.currentProsperity(level,
                instance.instanceId()))));
        BoundingBox bounds = start.getBoundingBox();
        BlockPos markerPosition = instance.mainTerminalPos() == null
            ? bounds.getCenter() : instance.mainTerminalPos();
        TradeMapDiscoveryInfo discovery =
            TradeMapSharedMarkerSavedData.get(level.getServer()).discoverTradePoint(
                instance.instanceId(), player.getGameProfile().getName(),
                System.currentTimeMillis());
        var resourceCatalog = TradePointDayProcessor.recoveredState(level,
            instance.instanceId()).resourceCatalog();
        String manufacturerName = definition.manufacturer() == null ? "-"
            : cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
                .manufacturer(definition.manufacturer())
                .map(manufacturer -> manufacturer.displayName().toComponent().getString())
                .orElse("");
        output.add(new TradeMapTradePointMarkersPacket.Entry(instance.instanceId(),
            dimension, structureId, definition.displayName(), prosperity,
            markerPosition, bounds.minX(), bounds.minZ(), bounds.maxX(),
            bounds.maxZ(), List.copyOf(resourceCatalog.acquisitionGoods()),
            List.copyOf(resourceCatalog.saleGoods()), discovery, manufacturerName));
    }

    private record CheckedPosition(ResourceLocation dimension, long blockPosition) {
    }
}
