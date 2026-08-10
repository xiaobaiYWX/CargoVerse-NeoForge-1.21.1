package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CargoDockingPortIndexTest {
    @Test
    void passivePortOwnershipIsMaintainedIncrementally() {
        CargoDockingPortIndex.LevelIndex index = new CargoDockingPortIndex.LevelIndex();
        BlockPos passivePort = new BlockPos(4, 5, 6);
        CargoDockingGroupKey first = new CargoDockingGroupKey(UUID.randomUUID(), "first");
        CargoDockingGroupKey second = new CargoDockingGroupKey(UUID.randomUUID(), "second");

        index.recordOwningGroup(passivePort, first);
        assertEquals(first, index.owningGroup(passivePort));

        index.clearOwningGroup(passivePort, second);
        assertEquals(first, index.owningGroup(passivePort));

        index.recordOwningGroup(passivePort, second);
        assertEquals(second, index.owningGroup(passivePort));

        index.remove(passivePort);
        assertNull(index.owningGroup(passivePort));
    }
}
