package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapNavigationDestinationTest {
    @Test
    void copiesTradePointNamePositionAndProsperity() {
        var destination = TradeMapNavigationDestination.from(marker(3,
            ResourceLocation.parse("cargoverse:harbor")));

        assertEquals("harbor", destination.markerId());
        assertEquals("Sky Harbor", destination.name().getString());
        assertEquals(new BlockPos(30, 80, 40), destination.position());
        assertEquals(3, destination.prosperityLevel());
        assertFalse(destination.playerTradePoint());
        assertNull(destination.ownerId());
    }

    @Test
    void preservesPlayerTradePointOwnerForTheMapAvatar() {
        UUID owner = UUID.randomUUID();
        var destination = TradeMapNavigationDestination.from(marker(
            TradeMapTradePointMarkersPacket.PLAYER_TRADE_POINT_LEVEL,
            ResourceLocation.parse("cargoverse:player_trade_point/" + owner)));

        assertTrue(destination.playerTradePoint());
        assertEquals(owner, destination.ownerId());
    }

    @Test
    void distanceUsesHorizontalWorldCoordinatesAndUpdatesWithPlayerPosition() {
        var destination = TradeMapNavigationDestination.from(marker(1,
            ResourceLocation.parse("cargoverse:harbor")));

        assertEquals(50.0D, destination.distanceFrom(new Vec3(0, -100, 0)), 1.0E-9);
        assertEquals(25.0D, destination.distanceFrom(new Vec3(15, 900, 20)), 1.0E-9);
        assertEquals(0.0D, destination.distanceFrom(new Vec3(30, 0, 40)), 1.0E-9);
    }

    @Test
    void destinationDoesNotKeepMutableInputPosition() {
        var position = new BlockPos.MutableBlockPos(30, 80, 40);
        var name = Component.literal("Original");
        var destination = new TradeMapNavigationDestination("id", name, position, 1, null, null);
        position.set(0, 0, 0);
        name.append(" changed");

        assertEquals(new BlockPos(30, 80, 40), destination.position());
        assertEquals("Original", destination.name().getString());
        destination.name().getSiblings().add(Component.literal(" edited by UI"));
        assertEquals("Original", destination.name().getString());
    }

    @Test
    void structureDestinationUsesItsOwnNameCoordinatesAndMapIcon() {
        var marker = new TradeMapStructureMarker("village-one",
            ResourceLocation.parse("minecraft:village_plains"),
            new BlockPos(30, 80, 40), 20, 30, 40, 50,
            new TradeMapDiscoveryInfo("Player", 0L), 0L);
        var destination = TradeMapNavigationDestination.from(marker);

        assertEquals("village-one", destination.markerId());
        var name = assertInstanceOf(net.minecraft.network.chat.contents.TranslatableContents.class,
            destination.name().getContents());
        assertEquals("screen.cargoverse.trade_map.structure.village", name.getKey());
        assertEquals(marker.position(), destination.position());
        assertEquals(TradeMapMarkerIcon.VILLAGE, destination.markerIcon());
        assertFalse(destination.playerTradePoint());
        assertNull(destination.ownerId());
        assertEquals(50.0D, destination.distanceFrom(Vec3.ZERO), 1.0E-9);
    }

    private static TradeMapTradePointMarker marker(int level, ResourceLocation structureId) {
        return new TradeMapTradePointMarker("harbor", structureId, "Sky Harbor", level,
            new BlockPos(30, 80, 40), 20, 30, 40, 50, List.of(), List.of(),
            new TradeMapDiscoveryInfo("Player", 0L), 0L);
    }
}
