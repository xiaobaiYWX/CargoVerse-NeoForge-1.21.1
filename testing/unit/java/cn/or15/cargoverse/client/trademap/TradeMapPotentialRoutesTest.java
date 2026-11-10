package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapPotentialRoutesTest {
    @Test
    void showOnMapUsesNearestDestinationsStableIdNotItsDisplayName() {
        var routes = TradeMapPotentialRoutes.select(Map.of("cargoverse:ore", 50L),
            List.of(marker("far", 100), marker("near", 30)), Vec3.ZERO);

        var route = routes.getFirst();
        assertTrue(route.demandKnown());
        assertEquals("near", route.destinationId());
        assertEquals("Same Name", route.destination().getString());
        assertEquals(30.0D, route.distance());
    }

    @Test
    void unknownDemandDoesNotProvideAMapDestination() {
        var route = TradeMapPotentialRoutes.select(Map.of("cargoverse:ore", 50L),
            List.of(), Vec3.ZERO).getFirst();

        assertFalse(route.demandKnown());
        assertEquals("", route.destinationId());
    }

    private static TradeMapTradePointMarker marker(String id, int x) {
        return new TradeMapTradePointMarker(id, ResourceLocation.parse("cargoverse:harbor"),
            "Same Name", 1, new BlockPos(x, 80, 0), x, 0, x + 1, 1,
            List.of("cargoverse:ore"), List.of(), new TradeMapDiscoveryInfo("", 0L), 0L);
    }
}
