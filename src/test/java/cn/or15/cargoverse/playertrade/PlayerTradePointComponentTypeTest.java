package cn.or15.cargoverse.playertrade;

import static org.junit.jupiter.api.Assertions.*;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class PlayerTradePointComponentTypeTest {
    @Test void readinessBitsAreStableAndIndependentFromEndpointOrdinals() {
        int combined = 0;
        for (var status : PlayerTradePointReadiness.values()) {
            assertEquals(0, combined & status.bit());
            combined |= status.bit();
            assertTrue(status.present(status.bit()));
            assertFalse(status.present(0));
        }
        assertEquals(0x1ff, combined);
        assertEquals(1 << 4, PlayerTradePointComponentType.BEACON.readiness().bit());
        assertEquals(1 << 8, PlayerTradePointReadiness.SETTLEMENT_UNIT.bit());
    }

    @Test void areasAreDerivedFactsNotBindableComponents() {
        assertEquals(6, PlayerTradePointComponentType.values().length);
        var endpoints = EnumSet.noneOf(PlayerTradePointReadiness.class);
        for (var type : PlayerTradePointComponentType.values()) {
            assertEquals(type.serializedName(), type.readiness().id());
            assertTrue(endpoints.add(type.readiness()));
        }
        assertFalse(endpoints.contains(PlayerTradePointReadiness.LOADING_AREA));
        assertFalse(endpoints.contains(PlayerTradePointReadiness.UNLOADING_AREA));
        assertFalse(endpoints.contains(PlayerTradePointReadiness.SETTLEMENT_UNIT));
        assertEquals(PlayerTradePointComponentType.LOADER, PlayerTradeAreaType.LOADING.terminalComponent());
        assertEquals(PlayerTradePointComponentType.UNLOADER, PlayerTradeAreaType.UNLOADING.terminalComponent());
    }
}
