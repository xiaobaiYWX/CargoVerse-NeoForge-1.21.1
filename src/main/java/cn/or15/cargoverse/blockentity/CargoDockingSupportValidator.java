package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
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
        Map<BlockPos, BlockPos> retainedMatches = new HashMap<>();
        Set<BlockPos> retainedPassives = new HashSet<>();
        List<CargoDockingPortBlockEntity> unmatchedConnectors = new ArrayList<>();
        for (CargoDockingPortBlockEntity connector : CargoDockingPortIndex.members(level, group)) {
            if (!connector.isActiveConnectorForGroup()
                || connector.getBlockPos().equals(mainConnector)) continue;
            BlockPos retainedPos = previous == null ? null
                : previous.secondaryMatches().get(connector.getBlockPos());
            CargoDockingPortBlockEntity retained = retainedPos == null ? null
                : dockingPort(level, retainedPos);
            if (retained != null && !retainedPassives.contains(retainedPos)
                && eligible(level, group, peerStructure, retained, mainPassive)
                && CargoDockingGeometry.tipDistance(level, connector, retained) <= RETAIN_DISTANCE
                && CargoDockingGeometry.directionsOpposed(level, connector, retained)) {
                BlockPos connectorPos = connector.getBlockPos().immutable();
                BlockPos passivePos = retained.getBlockPos().immutable();
                retainedMatches.put(connectorPos, passivePos);
                retainedPassives.add(passivePos);
            } else {
                unmatchedConnectors.add(connector);
            }
        }
        if (unmatchedConnectors.isEmpty()) {
            return snapshotOrPrevious(mainConnector, mainPassive, retainedMatches, previous);
        }

        List<Candidate> edges = new ArrayList<>();
        for (CargoDockingPortBlockEntity connector : unmatchedConnectors) {
            for (CargoDockingPortBlockEntity passive
                : CargoDockingPortIndex.nearby(level, connector, ENTRY_DISTANCE)) {
                if (!eligible(level, group, peerStructure, passive, mainPassive)) continue;
                if (retainedPassives.contains(passive.getBlockPos())) continue;
                double distance = CargoDockingGeometry.tipDistance(level, connector, passive);
                if (distance <= ENTRY_DISTANCE
                    && CargoDockingGeometry.directionsOpposed(level, connector, passive)) {
                    edges.add(new Candidate(connector.getBlockPos().immutable(),
                        passive.getBlockPos().immutable(), distance, false));
                }
            }
        }
        retainedMatches.putAll(maximumMatching(edges));
        return snapshotOrPrevious(mainConnector, mainPassive, retainedMatches, previous);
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

    private static CargoDockingPortBlockEntity dockingPort(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity port ? port : null;
    }

    private static CargoDockingSupportSnapshot snapshotOrPrevious(
        BlockPos mainConnector, BlockPos mainPassive, Map<BlockPos, BlockPos> matches,
        CargoDockingSupportSnapshot previous) {
        if (previous != null && mainConnector.equals(previous.mainConnector())
            && mainPassive.equals(previous.mainPassive())
            && matches.equals(previous.secondaryMatches())) return previous;
        return new CargoDockingSupportSnapshot(mainConnector, mainPassive, matches);
    }

    record Candidate(BlockPos connector, BlockPos passive, double distance, boolean retained) {
    }
}
