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
        assertEquals(0x3f3, combined);
        assertEquals(1 << 9, PlayerTradePointReadiness.BIO_PACKER.bit());
        assertEquals(1 << 4, PlayerTradePointComponentType.BEACON.readiness().bit());
        assertEquals(1 << 8, PlayerTradePointReadiness.SETTLEMENT_UNIT.bit());
    }

    @Test void areasAreDerivedFactsNotBindableComponents() {
        assertEquals(java.util.Set.of("loader", "unloader", "beacon", "information_cabinet",
            "inventory_terminal", "bio_packer"),
            java.util.Arrays.stream(PlayerTradePointComponentType.values()).map(PlayerTradePointComponentType::serializedName)
                .collect(java.util.stream.Collectors.toSet()));
        var endpoints = EnumSet.noneOf(PlayerTradePointReadiness.class);
        for (var type : PlayerTradePointComponentType.values()) {
            assertEquals(type.serializedName(), type.readiness().id());
            assertTrue(endpoints.add(type.readiness()));
        }
        assertTrue(java.util.Arrays.stream(PlayerTradePointReadiness.values()).noneMatch(type -> type.id().endsWith("_area")));
        assertFalse(endpoints.contains(PlayerTradePointReadiness.SETTLEMENT_UNIT));
        assertFalse(endpoints.contains(PlayerTradePointReadiness.STORAGE));
        assertEquals(java.util.Set.of("LOADING", "UNLOADING", "MANAGEMENT", "BIOLOGICAL"),
            java.util.Arrays.stream(PlayerTradeAreaType.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet()));
    }
}
