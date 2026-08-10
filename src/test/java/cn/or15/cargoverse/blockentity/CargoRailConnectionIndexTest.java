package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CargoRailConnectionIndexTest {
    @Test
    void keepsAllLookupViewsInSync() {
        CargoRailConnectionIndex<String> index = new CargoRailConnectionIndex<>();
        BlockPos interfacePos = new BlockPos(3, 5, 7);
        UUID path = UUID.randomUUID();
        UUID cargo = UUID.randomUUID();

        index.put(interfacePos, path, cargo, "connection");
        assertEquals("connection", index.byInterface().get(interfacePos));
        assertEquals("connection", index.forPath(path).get(interfacePos));
        assertEquals("connection", index.forCargo(cargo));

        index.remove(interfacePos, path, cargo, "connection");
        assertFalse(index.byInterface().containsKey(interfacePos));
        assertTrue(index.forPath(path).isEmpty());
        assertFalse(index.containsCargo(cargo));
    }

    @Test
    void movesOnlyThePathLookup() {
        CargoRailConnectionIndex<Object> index = new CargoRailConnectionIndex<>();
        BlockPos interfacePos = BlockPos.ZERO;
        UUID oldPath = UUID.randomUUID();
        UUID newPath = UUID.randomUUID();
        UUID cargo = UUID.randomUUID();
        Object connection = new Object();

        index.put(interfacePos, oldPath, cargo, connection);
        index.movePath(interfacePos, oldPath, newPath, connection);

        assertTrue(index.forPath(oldPath).isEmpty());
        assertSame(connection, index.forPath(newPath).get(interfacePos));
        assertSame(connection, index.forCargo(cargo));
    }

    @Test
    void rejectsSilentInterfaceReplacement() {
        CargoRailConnectionIndex<Object> index = new CargoRailConnectionIndex<>();
        BlockPos interfacePos = BlockPos.ZERO;
        index.put(interfacePos, UUID.randomUUID(), UUID.randomUUID(), new Object());

        assertThrows(IllegalStateException.class,
            () -> index.put(interfacePos, UUID.randomUUID(), UUID.randomUUID(), new Object()));
    }
}
