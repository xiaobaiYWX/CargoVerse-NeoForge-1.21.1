package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapStructureMarkerStoreTest {
    @Test
    void persistsAndUpdatesDiscoveredInstances(@TempDir Path directory) {
        TradeMapStructureMarkerStore store = new TradeMapStructureMarkerStore(directory);
        store.putAll(List.of(entry("one", "example:castle", new BlockPos(10, 70, 20))));
        store.putAll(List.of(entry("one", "example:castle", new BlockPos(12, 72, 22))));
        store.flush();

        TradeMapStructureMarkerStore reloaded =
            new TradeMapStructureMarkerStore(directory);
        TradeMapStructureMarker marker = reloaded.markers().iterator().next();
        assertEquals(1, reloaded.markers().size());
        assertEquals(List.of(marker), reloaded.markersInside(0, 0, 4, 40));
        assertTrue(reloaded.markersInside(100, 100, 200, 200).isEmpty());
        assertEquals(ResourceLocation.parse("example:castle"), marker.structureId());
        assertEquals(TradeMapMarkerIcon.UNKNOWN_STRUCTURE, marker.icon());
        assertEquals("Castle", marker.mapName().getString());
        assertEquals(new BlockPos(12, 72, 22), marker.position());
        assertEquals(2, marker.minX());
        assertEquals(32, marker.maxZ());
        assertEquals("Alice", marker.discovery().playerName());
        assertEquals(1_700_000_000_000L, marker.discovery().discoveredAt());
        assertTrue(marker.lastVisitedAt() > 0L);
    }

    @Test
    void sharedDiscoveryDoesNotCountAsTheRecipientsVisit(@TempDir Path directory) {
        TradeMapStructureMarkerStore store = new TradeMapStructureMarkerStore(directory);
        TradeMapStructureMarkersPacket.Entry shared = entry("shared",
            "example:ruins", BlockPos.ZERO);
        store.putAll(List.of(new TradeMapStructureMarkersPacket.Entry(
            shared.instanceId(), shared.dimension(), shared.structureId(),
            shared.position(),
            shared.minX(), shared.minZ(), shared.maxX(), shared.maxZ(),
            shared.discovery(), false)));

        TradeMapStructureMarker marker = store.markers().iterator().next();
        assertEquals("Alice", marker.discovery().playerName());
        assertEquals(0L, marker.lastVisitedAt());
    }

    @Test
    void structureDiscoveryPacketRetainsIdentityAndVisitData() {
        var packet = new TradeMapStructureMarkersPacket(List.of(
            entry("vanilla", "minecraft:village_plains", BlockPos.ZERO),
            entry("modded", "example:ruins", new BlockPos(10, 64, -5))));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            TradeMapStructureMarkersPacket.STREAM_CODEC.encode(buffer, packet);
            assertEquals(packet, TradeMapStructureMarkersPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    private static TradeMapStructureMarkersPacket.Entry entry(
        String instance, String structure, BlockPos position) {
        return new TradeMapStructureMarkersPacket.Entry(instance,
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse(structure), position,
            position.getX() - 10, position.getZ() - 10,
            position.getX() + 10, position.getZ() + 10,
            new TradeMapDiscoveryInfo("Alice", 1_700_000_000_000L), true);
    }
}
