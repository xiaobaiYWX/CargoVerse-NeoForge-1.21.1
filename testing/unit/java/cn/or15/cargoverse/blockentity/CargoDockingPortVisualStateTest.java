package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingPortVisualStateTest {
    @Test
    void serializedStateIsStableAndOldOrInvalidDataFallsBackToReady() {
        assertEquals("normal", CargoDockingPortVisualState.NORMAL.serializedName());
        assertEquals(CargoDockingPortVisualState.CLOSING,
            CargoDockingPortVisualState.fromSerialized("closing"));
        assertEquals(CargoDockingPortVisualState.READY,
            CargoDockingPortVisualState.fromSerialized(""));
        assertEquals(CargoDockingPortVisualState.READY,
            CargoDockingPortVisualState.fromSerialized("unknown"));
    }
}
