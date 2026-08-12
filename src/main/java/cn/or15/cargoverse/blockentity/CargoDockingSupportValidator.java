package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        List<Candidate> edges = new ArrayList<>();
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
                    edges.add(new Candidate(connector.getBlockPos().immutable(),
                        passive.getBlockPos().immutable(), distance, retained));
                }
            }
        }
        return new CargoDockingSupportSnapshot(mainConnector, mainPassive,
            maximumMatching(edges));
    }

    static Map<BlockPos, BlockPos> maximumMatching(List<Candidate> input) {
        List<Candidate> edges = new ArrayList<>(input == null ? List.of() : input);
        edges.sort(Comparator.comparing(Candidate::retained).reversed()
            .thenComparingDouble(Candidate::distance)
            .thenComparingLong(edge -> edge.passive().asLong()));
        Map<BlockPos, List<Candidate>> candidates = new HashMap<>();
        for (Candidate edge : edges) {
            candidates.computeIfAbsent(edge.connector(), ignored -> new ArrayList<>()).add(edge);
        }
        Map<BlockPos, BlockPos> connectorByPassive = new HashMap<>();
        candidates.keySet().stream().sorted(Comparator.comparingLong(BlockPos::asLong))
            .forEach(connector -> assign(connector, new java.util.HashSet<>(),
                candidates, connectorByPassive));
        Map<BlockPos, BlockPos> matches = new HashMap<>();
        connectorByPassive.forEach((passive, connector) -> matches.put(connector, passive));
        return Map.copyOf(matches);
    }

    private static boolean assign(BlockPos connector, java.util.Set<BlockPos> visitedConnectors,
                                  Map<BlockPos, List<Candidate>> candidates,
                                  Map<BlockPos, BlockPos> connectorByPassive) {
        if (!visitedConnectors.add(connector)) return false;
        for (Candidate edge : candidates.getOrDefault(connector, List.of())) {
            BlockPos displaced = connectorByPassive.get(edge.passive());
            if (displaced == null || assign(displaced, visitedConnectors,
                candidates, connectorByPassive)) {
                connectorByPassive.put(edge.passive(), connector);
                return true;
            }
        }
        return false;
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

    record Candidate(BlockPos connector, BlockPos passive, double distance, boolean retained) {
    }
}
