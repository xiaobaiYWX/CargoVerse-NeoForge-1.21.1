package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingSupportSnapshotTest {
    @Test
    void mainConstraintAndUniqueSecondaryMatchesDetermineCapacity() {
        BlockPos main = new BlockPos(0, 0, 0);
        BlockPos mainPassive = new BlockPos(1, 0, 0);
        BlockPos secondary = new BlockPos(0, 2, 0);
        BlockPos secondaryPassive = new BlockPos(1, 2, 0);
        CargoDockingSupportSnapshot snapshot = new CargoDockingSupportSnapshot(
            main, mainPassive, Map.of(secondary, secondaryPassive));

        assertEquals(2, snapshot.validConnectorCount());
        assertTrue(snapshot.connectorValid(main));
        assertTrue(snapshot.connectorValid(secondary));
        assertFalse(snapshot.connectorValid(new BlockPos(0, 4, 0)));
        assertEquals(1, snapshot.secondaryPassivePorts().size());
        assertEquals(Set.of(mainPassive, secondaryPassive), snapshot.allPassivePorts());
    }

    @Test
    void supportMatchingMaximizesUniqueConnectorCount() {
        BlockPos firstConnector = new BlockPos(0, 0, 0);
        BlockPos secondConnector = new BlockPos(0, 1, 0);
        BlockPos firstPassive = new BlockPos(1, 0, 0);
        BlockPos secondPassive = new BlockPos(1, 1, 0);
        Map<BlockPos, BlockPos> matches = CargoDockingSupportValidator.maximumMatching(List.of(
            new CargoDockingSupportValidator.Candidate(firstConnector, firstPassive, 0.01D, false),
            new CargoDockingSupportValidator.Candidate(firstConnector, secondPassive, 0.02D, false),
            new CargoDockingSupportValidator.Candidate(secondConnector, firstPassive, 0.03D, false)
        ));

        assertEquals(2, matches.size());
        assertEquals(secondPassive, matches.get(firstConnector));
        assertEquals(firstPassive, matches.get(secondConnector));
    }
}
