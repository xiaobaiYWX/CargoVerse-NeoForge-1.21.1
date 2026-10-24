package cn.or15.cargoverse.playertrade;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeLogisticsTopologyTest {
    private static PlayerTradeLogisticsTopology graph(boolean loop, boolean loaded) {
        var nodes = new LinkedHashMap<BlockPos, Integer>();
        nodes.put(new BlockPos(0, 0, 0), 1); nodes.put(new BlockPos(1, 0, 0), 2);
        nodes.put(new BlockPos(2, 0, 0), 3); nodes.put(new BlockPos(1, 0, 1), 3);
        nodes.put(new BlockPos(1, 0, 2), 4); nodes.put(new BlockPos(1, 0, 3), 5);
        if (loop) { nodes.put(new BlockPos(2, 0, 1), 4); nodes.put(new BlockPos(2, 0, 2), 5); }
        var layouts = new HashMap<BlockPos, PlayerTradeTunnelShape>();
        for (var pos : nodes.keySet()) {
            int mask = 0;
            for (var d : Direction.Plane.HORIZONTAL) if (nodes.containsKey(pos.relative(d))) mask |= PlayerTradeTunnelShape.bit(d);
            layouts.put(pos, PlayerTradeTunnelShape.planar(mask, Direction.Axis.X));
        }
        var a = new BlockPos(3, 0, 0); var b = new BlockPos(1, 0, 4); var core = new BlockPos(-1, 0, 0);
        var live = new HashSet<>(nodes.keySet()); if (!loaded) live.remove(new BlockPos(1, 0, 2));
        return new PlayerTradeLogisticsTopology(nodes, layouts, live,
            Map.of(a, Set.of(new BlockPos(2, 0, 0)), b, Set.of(new BlockPos(1, 0, 3))),
            Map.of(a, Set.of(a), b, Set.of(b)), List.of(core));
    }
    @Test void actualUndirectedEdgesDistinguishATreeFromABfsTreeWithBackEdges() {
        assertTrue(graph(false, true).tree);
        var cyclic = graph(true, true);
        assertFalse(cyclic.tree);
        assertEquals(cyclic.edges.size() - 1, cyclic.parents.size(), "A complete BFS tree alone must not certify pruning");
    }
    @Test void anUntouchedWitnessSurvivesADifferentBranchCutEvenInsideALoopyNetwork() {
        for (boolean loop : new boolean[]{false, true}) {
            var proof = graph(loop, true);
            assertFalse(proof.routeAffected(new BlockPos(3, 0, 0), new BlockPos(1, 0, 3)));
            assertTrue(proof.routeAffected(new BlockPos(1, 0, 4), new BlockPos(1, 0, 3)));
            assertTrue(proof.routeAffected(new BlockPos(3, 0, 0), new BlockPos(-1, 0, 0)));
        }
    }
    @Test void unloadedAndUnknownRoutesNeverBecomeLocalProofs() {
        var proof = graph(false, false);
        assertFalse(proof.tree);
        assertTrue(proof.routeAffected(new BlockPos(3, 0, 0), new BlockPos(100, 0, 0)));
        assertTrue(graph(false, true).routeAffected(new BlockPos(90, 0, 0), new BlockPos(100, 0, 0)));
    }
}
