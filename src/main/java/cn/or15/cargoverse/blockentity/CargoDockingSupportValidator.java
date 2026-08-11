package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Matches visual group connectors to unique passive ports on the physically docked structure. */
final class CargoDockingSupportValidator {
    static final double ENTRY_DISTANCE = CargoDockingPairingService.LOCK_DISTANCE;
    static final double RETAIN_DISTANCE = 0.25D;

    private CargoDockingSupportValidator() {
    }

    static CargoDockingSupportSnapshot validate(ServerLevel level, CargoDockingGroupKey group,
                                                 UUID peerStructure, BlockPos mainConnector,
                                                 BlockPos mainPassive,
                                                 CargoDockingSupportSnapshot previous) {
        if (level == null || group == null || peerStructure == null
            || mainConnector == null || mainPassive == null) {
            return CargoDockingSupportSnapshot.mainOnly(mainConnector, mainPassive);
        }
        List<Edge> edges = new ArrayList<>();
        for (CargoDockingPortBlockEntity connector : CargoDockingPortIndex.members(level, group)) {
            if (!connector.isActiveConnectorForGroup()
                || connector.getBlockPos().equals(mainConnector)) continue;
            for (CargoDockingPortBlockEntity passive
                : CargoDockingPortIndex.nearby(level, connector, RETAIN_DISTANCE)) {
                if (!eligible(level, group, peerStructure, passive, mainPassive)) continue;
                boolean retained = previous != null
                    && passive.getBlockPos().equals(previous.secondaryMatches().get(connector.getBlockPos()));
                double distance = CargoDockingGeometry.tipDistance(level, connector, passive);
                double limit = retained ? RETAIN_DISTANCE : ENTRY_DISTANCE;
                if (distance <= limit && CargoDockingGeometry.directionsOpposed(level, connector, passive)) {
                    edges.add(new Edge(connector.getBlockPos().immutable(),
                        passive.getBlockPos().immutable(), distance));
                }
            }
        }
        edges.sort(Comparator.comparingDouble(Edge::distance)
            .thenComparingLong(edge -> edge.connector().asLong())
            .thenComparingLong(edge -> edge.passive().asLong()));
        Map<BlockPos, BlockPos> matches = new HashMap<>();
        Set<BlockPos> usedPassives = new HashSet<>();
        for (Edge edge : edges) {
            if (matches.containsKey(edge.connector()) || !usedPassives.add(edge.passive())) continue;
            matches.put(edge.connector(), edge.passive());
        }
        return new CargoDockingSupportSnapshot(mainConnector, mainPassive, matches);
    }

    private static boolean eligible(ServerLevel level, CargoDockingGroupKey group,
                                    UUID peerStructure, CargoDockingPortBlockEntity passive,
                                    BlockPos mainPassive) {
        if (passive == null || !passive.isPassivePort()
            || passive.getBlockPos().equals(mainPassive) || passive.hasOtherPort()) return false;
        SubLevel subLevel = passive.getLatestSubLevel();
        if (subLevel == null || !peerStructure.equals(subLevel.getUniqueId())) return false;
        if (CargoDockingPortIndex.owningGroup(level, passive.getBlockPos()) != null) return false;
        CargoDockingGroupKey supportOwner = CargoDockingPortIndex.supportOwner(level, passive.getBlockPos());
        return supportOwner == null || supportOwner.equals(group);
    }

    private record Edge(BlockPos connector, BlockPos passive, double distance) {
    }
}
