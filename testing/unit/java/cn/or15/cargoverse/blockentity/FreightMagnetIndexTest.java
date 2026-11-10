package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreightMagnetIndexTest {
    @Test
    void targetAndPeerReferencesAreMaintainedIncrementally() {
        FreightMagnetIndex.LevelIndex index = new FreightMagnetIndex.LevelIndex();
        BlockPos first = new BlockPos(1, 2, 3);
        BlockPos second = new BlockPos(4, 5, 6);
        BlockPos target = new BlockPos(7, 8, 9);
        FreightMagnetIndex.StructurePair pair = FreightMagnetIndex.StructurePair.of(
            UUID.randomUUID(), UUID.randomUUID());

        index.setTarget(first, target);
        assertEquals(Set.of(first), index.referencesTo(target));

        index.recordPair(first, second, pair);
        assertEquals(second, index.peerOf(first));
        assertEquals(first, index.peerOf(second));
        assertEquals(Set.of(first), index.referencesTo(target));
        assertTrue(index.hasDock(pair));

        index.clearPair(first);
        assertNull(index.peerOf(first));
        assertNull(index.peerOf(second));
        assertFalse(index.hasDock(pair));
        assertEquals(Set.of(first), index.referencesTo(target));

        index.setTarget(first, null);
        assertTrue(index.referencesTo(target).isEmpty());
    }

    @Test
    void structurePairsAreOrderIndependentAndRejectInvalidPairs() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertEquals(FreightMagnetIndex.StructurePair.of(first, second),
            FreightMagnetIndex.StructurePair.of(second, first));
        assertNull(FreightMagnetIndex.StructurePair.of(first, first));
        assertNull(FreightMagnetIndex.StructurePair.of(null, second));
    }
}
