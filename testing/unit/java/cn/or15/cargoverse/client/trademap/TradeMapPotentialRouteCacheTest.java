package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapPotentialRouteCacheTest {
    private final TradeMapPotentialRouteCache cache = new TradeMapPotentialRouteCache();
    private final List<TradeMapTradePointMarker> markers = List.of(new TradeMapTradePointMarker(
        "harbor", ResourceLocation.parse("cargoverse:harbor"), "Harbor", 1,
        new BlockPos(100, 80, 0), 100, 0, 101, 1, List.of("cargoverse:ore"), List.of(),
        new TradeMapDiscoveryInfo("", 0L), 0L));

    @Test
    void reusesForOneSecondThenUpdatesDistanceAndHandlesClockRollback() {
        var cargo = Map.of("cargoverse:ore", 50L);
        var initial = cache.get(cargo, 0, Vec3.ZERO, markers);
        assertSame(initial, cache.get(cargo, 19, new Vec3(30, 0, 0), markers));
        assertEquals(70.0D, cache.get(cargo, 20, new Vec3(30, 0, 0), markers).getFirst().distance());
        assertEquals(80.0D, cache.get(cargo, 2, new Vec3(20, 0, 0), markers).getFirst().distance());
    }

    @Test
    void detectsMutableCargoChangesAndInvalidatesForMarkerOrSessionChanges() {
        var cargo = new HashMap<>(Map.of("cargoverse:ore", 50L));
        assertEquals(50L, cache.get(cargo, 0, Vec3.ZERO, markers).getFirst().units());
        cargo.put("cargoverse:ore", 60L);
        assertEquals(60L, cache.get(cargo, 1, Vec3.ZERO, markers).getFirst().units());

        cache.invalidate();
        assertFalse(cache.get(cargo, 1, Vec3.ZERO, List.of()).getFirst().demandKnown());
        cache.invalidate();
        assertTrue(cache.get(cargo, 1, Vec3.ZERO, markers).getFirst().demandKnown());
    }
}
