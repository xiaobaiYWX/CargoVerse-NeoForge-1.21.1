package cn.or15.cargoverse.playertrade.enclosure;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EnclosureTopologyTest {
    private static List<BlockPos> outerBoundary(Set<BlockPos> nodes, BlockPos core) {
        var graph=new HashMap<BlockPos,Set<BlockPos>>();
        for(var pos:nodes) {
            var neighbours=new HashSet<BlockPos>();
            for(var direction:Direction.Plane.HORIZONTAL) if(nodes.contains(pos.relative(direction))) neighbours.add(pos.relative(direction));
            graph.put(pos,neighbours);
        }
        return EnclosureTopology.outerBoundary(graph,core);
    }

    private static Set<BlockPos> ring(int x0, int z0, int x1, int z1) {
        var nodes = new HashSet<BlockPos>();
        for (int x = x0; x <= x1; x++) { nodes.add(new BlockPos(x, 10, z0)); nodes.add(new BlockPos(x, 10, z1)); }
        for (int z = z0; z <= z1; z++) { nodes.add(new BlockPos(x0, 10, z)); nodes.add(new BlockPos(x1, 10, z)); }
        return nodes;
    }
    private static BlockPos at(int x, int z) { return new BlockPos(x, 10, z); }

    @Test void closedRingHasExactInteriorAndBreakingItInvalidates() {
        var nodes = ring(-5, -5, 0, 0);
        var core = at(-5,-5);
        var boundary = outerBoundary(nodes,core);
        assertEquals(20,boundary.size());
        assertEquals(boundary,outerBoundary(nodes,at(0,0)));
        var region = new EnclosureRegion(boundary,8);
        assertEquals(16,region.columnCount());
        assertEquals(4,region.capacity());
        var floors = java.util.stream.StreamSupport.stream(region.floorPositions().spliterator(),false).toList();
        assertEquals(16,new HashSet<>(floors).size());
        assertTrue(floors.stream().allMatch(pos -> region.contains(Vec3.atBottomCenterOf(pos))));
        assertTrue(region.contains(new Vec3(-3.5,10,-3.5)));
        assertFalse(region.contains(new Vec3(-4.5,10,-4.5)),"Fence columns are not storage");
        assertFalse(region.contains(new Vec3(-3.5,18,-3.5)));
        nodes.remove(at(-3,-5));
        assertTrue(outerBoundary(nodes,core).isEmpty());
    }

    @Test void oneBridgeDoesNotMergeButTwoConnectionsFormSharedOuterBoundary() {
        var nodes = ring(0,0,4,4); nodes.addAll(ring(8,0,12,4));
        for (int x = 5; x < 8; x++) nodes.add(at(x,1));
        var left = at(0,0); var right = at(12,0);
        assertEquals(16,outerBoundary(nodes,left).size());
        assertEquals(16,outerBoundary(nodes,right).size());
        for (int x = 5; x < 8; x++) nodes.add(at(x,3));
        var boundary = outerBoundary(nodes,left);
        assertEquals(36,boundary.size());
        assertEquals(boundary,outerBoundary(nodes,right));
        assertTrue(new EnclosureRegion(boundary,8).contains(new Vec3(6.5,10,2.5)));
    }

    @Test void touchingAtOneVertexAndDanglingBranchesRemainSeparate() {
        var nodes = ring(0,0,4,4); nodes.addAll(ring(4,4,8,8));
        for (int x = -1; x >= -20; x--) nodes.add(at(x,0));
        assertEquals(16,outerBoundary(nodes,at(0,0)).size());
        assertEquals(16,outerBoundary(nodes,at(8,8)).size());
        assertEquals(16,outerBoundary(nodes,at(4,4)).size());
    }

    @Test void aCoreOnAnArticulationUsesTheLongestOuterCycleDeterministically() {
        var nodes = ring(0,0,5,5); nodes.addAll(ring(5,5,7,15));
        assertEquals(24,outerBoundary(nodes,at(5,5)).size());
        var first = outerBoundary(nodes,at(5,5));
        var shuffled = new ArrayList<>(nodes);Collections.shuffle(shuffled,new Random(42));
        assertEquals(first,outerBoundary(new LinkedHashSet<>(shuffled),at(5,5)));
        assertEquals(20,outerBoundary(nodes,at(0,0)).size());
    }

    @Test void concaveInteriorExcludesNotchAndChecksWholeReleaseBox() {
        // L-shaped union of two rectangles; remove the shared interior boundary.
        var nodes = ring(0,0,6,3); nodes.addAll(ring(0,3,3,6));
        nodes.remove(at(1,3)); nodes.remove(at(2,3));
        var region = new EnclosureRegion(outerBoundary(nodes,at(0,0)),8);
        assertTrue(region.contains(new Vec3(1.5,10,4.5)));
        assertTrue(region.contains(new Vec3(4.5,10,1.5)));
        assertFalse(region.contains(new Vec3(4.5,10,4.5)),"Bounding-box notch must stay outside");
        assertTrue(region.contains(new AABB(1.1,10,1.1,1.9,12,1.9)));
        assertFalse(region.contains(new AABB(2.5,10,2.5,4.5,12,4.5)));
    }

    @Test void internalDividerDoesNotShrinkOuterBoundary() {
        var nodes = ring(0,0,8,6);
        for (int z = 1; z < 6; z++) nodes.add(at(4,z));
        var boundary = outerBoundary(nodes,at(0,0));
        assertEquals(28,boundary.size());
        assertEquals(35,new EnclosureRegion(boundary,8).columnCount());
    }

    @Test void maximumConfiguredPerimeterUsesAnIterativeWalk() {
        var nodes = ring(-16,-16,16,16);
        var boundary = outerBoundary(nodes,at(-16,-16));
        assertEquals(128,boundary.size());
        assertEquals(31*31,new EnclosureRegion(boundary,8).columnCount());
    }
    @Test void capacityUsesOnlyInteriorFloorAreaAndRoundsDown() {
        var boundary=outerBoundary(ring(0,0,8,6),at(0,0));
        assertEquals(35,new EnclosureRegion(boundary,8).columnCount());
        assertEquals(8,new EnclosureRegion(boundary,8).capacity());
        assertEquals(8,new EnclosureRegion(boundary,32).capacity());
        var tiny=outerBoundary(ring(0,0,4,2),at(0,0));
        assertEquals(3,new EnclosureRegion(tiny,8).columnCount());
        assertEquals(0,new EnclosureRegion(tiny,8).capacity());
    }
}
