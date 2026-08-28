package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapTradePointMarkerStoreTest {
    @Test
    void persistsMarkersAndUpdatesProsperityFromTerminal(@TempDir Path directory) {
        BlockPos terminal = new BlockPos(120, 80, -45);
        TradeMapTradePointMarkerStore store =
            new TradeMapTradePointMarkerStore(directory);
        store.putAll(List.of(new TradeMapTradePointMarkersPacket.Entry(
            "trade-point-one",
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("cargoverse:cloud_farm"),
            "Sky Harbor",
            2,
            terminal,
            100,
            -60,
            145,
            -20,
            new TradeMapDiscoveryInfo("Alice", 1_700_000_000_000L)
        )));
        store.updateTerminalData(new BlockPos(121, 82, -44), 5,
            List.of("cargoverse:agriculture/agriculture"), List.of("cargoverse:general_supplies/supplies"));
        store.flush();

        TradeMapTradePointMarker reloaded =
            new TradeMapTradePointMarkerStore(directory).markers().iterator().next();
        assertEquals("trade-point-one", reloaded.instanceId());
        assertEquals("Sky Harbor", reloaded.displayName());
        assertEquals(5, reloaded.prosperityLevel());
        assertEquals(terminal, reloaded.position());
        assertEquals(ResourceLocation.parse("cargoverse:cloud_farm"),
            reloaded.structureId());
        assertEquals(List.of("cargoverse:agriculture/agriculture"), reloaded.consumedCargoGoods());
        assertEquals(List.of("cargoverse:general_supplies/supplies"), reloaded.outputCargoGoods());
        assertEquals(true, reloaded.catalogKnown());
        assertEquals("Alice", reloaded.discovery().playerName());
        assertEquals(1_700_000_000_000L, reloaded.discovery().discoveredAt());
        assertEquals(true, reloaded.lastVisitedAt() > 0L);
        assertEquals(100, reloaded.minX());
        assertEquals(-20, reloaded.maxZ());
        TradeMapTradePointMarkerStore reloadedStore =
            new TradeMapTradePointMarkerStore(directory);
        assertEquals(1, reloadedStore.markersInside(90, -50, 105, -40).size());
        assertEquals(0, reloadedStore.markersInside(500, 500, 600, 600).size());
    }

    @Test
    void clampsProsperityToSupportedIconRange(@TempDir Path directory) {
        TradeMapTradePointMarkerStore store =
            new TradeMapTradePointMarkerStore(directory);
        BlockPos terminal = BlockPos.ZERO;
        store.putAll(List.of(new TradeMapTradePointMarkersPacket.Entry(
            "trade-point-one",
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("cargoverse:cloud_farm"),
            "Test",
            99,
            terminal,
            0,
            0,
            1,
            1,
            new TradeMapDiscoveryInfo("Alice", 1_700_000_000_000L)
        )));

        TradeMapTradePointMarker marker = store.markers().iterator().next();
        assertEquals(5, marker.prosperityLevel());
        store.updateTerminalData(terminal, -4, List.of(), List.of());
        assertEquals(0, store.markers().iterator().next().prosperityLevel());
    }
}
