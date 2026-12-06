package cn.or15.cargoverse.navigation;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationKineticSourceIndexTest {
    @Test void largeStableNetworkReusesTheSameDescendantListWithoutRecursiveTraversal() {
        var index = new NavigationKineticSourceIndex();
        var positions = new BlockPos[10_000];
        for (int node = 0; node < positions.length; node++) positions[node] = new BlockPos(node, 0, 0);
        updateChain(index, positions);
        var descendants = index.descendantsOf(positions[0]);
        assertEquals(9_999, descendants.size());
        for (int update = 0; update < 50; update++) {
            updateChain(index, positions);
            assertSame(descendants, index.descendantsOf(positions[0]));
        }
        assertThrows(UnsupportedOperationException.class, () -> descendants.clear());
    }

    @Test void equalMemberCountDoesNotHideRewiringOrReplacement() {
        var index = new NavigationKineticSourceIndex();
        var root = BlockPos.ZERO;
        var first = root.east();
        var second = root.east(2);
        index.beginUpdate(); index.observe(first, root); index.observe(second, first); index.finishUpdate();
        assertEquals(2, index.descendantsOf(root).size());
        index.beginUpdate(); index.observe(first, root); index.observe(second, root.west()); index.finishUpdate();
        assertEquals(java.util.List.of(first), index.descendantsOf(root));
        index.beginUpdate(); index.observe(first, root); index.observe(root.north(), first); index.finishUpdate();
        assertEquals(java.util.List.of(first, root.north()), index.descendantsOf(root));
    }

    @Test void disappearingSourcesClearTheCachedSubtree() {
        var index = new NavigationKineticSourceIndex();
        index.beginUpdate(); index.observe(BlockPos.ZERO.east(), BlockPos.ZERO); index.finishUpdate();
        assertEquals(1, index.descendantsOf(BlockPos.ZERO).size());
        index.beginUpdate(); index.finishUpdate();
        assertTrue(index.descendantsOf(BlockPos.ZERO).isEmpty());
    }

    @Test void cyclesAreBoundedAndUpstreamAndUnrelatedBranchesAreExcluded() {
        var index = new NavigationKineticSourceIndex();
        var root = BlockPos.ZERO;
        index.beginUpdate();
        index.observe(root, root.east());
        index.observe(root.east(), root);
        index.observe(root.west(), root.below());
        index.finishUpdate();
        assertEquals(java.util.List.of(root.east()), index.descendantsOf(root));
    }

    @Test void mutablePositionsCannotCorruptTheIndex() {
        var index = new NavigationKineticSourceIndex();
        var position = new BlockPos.MutableBlockPos(1, 0, 0);
        var source = new BlockPos.MutableBlockPos(0, 0, 0);
        index.beginUpdate(); index.observe(position, source); index.finishUpdate();
        position.set(100, 0, 0); source.set(200, 0, 0);
        assertEquals(java.util.List.of(new BlockPos(1, 0, 0)), index.descendantsOf(BlockPos.ZERO));
    }

    @Test void manyGuideRootsEvictOldListsWithoutChangingTraversalResults() {
        var index = new NavigationKineticSourceIndex();
        index.beginUpdate();
        for (int root = 0; root < 40; root++) index.observe(new BlockPos(root, 1, 0), new BlockPos(root, 0, 0));
        index.finishUpdate();
        var first = index.descendantsOf(BlockPos.ZERO);
        for (int root = 1; root < 40; root++) index.descendantsOf(new BlockPos(root, 0, 0));
        var restored = index.descendantsOf(BlockPos.ZERO);
        assertEquals(first, restored);
        assertNotSame(first, restored, "Old root lists should not remain unbounded");
    }

    private static void updateChain(NavigationKineticSourceIndex index, BlockPos[] positions) {
        index.beginUpdate();
        for (int node = 1; node < positions.length; node++) index.observe(positions[node], positions[node - 1]);
        index.finishUpdate();
    }
}
