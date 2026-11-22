package cn.or15.cargoverse.cargo.transport.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportImpactSampler.*;

class TransportObservationTest {
    private static final TransportCalibration K=TransportCalibration.DEFAULT;
    @Test void biomeClimateUsesOnlyTheBoundedBaseTemperature() {
        assertEquals(40,K.environment().biomeTemperature(1));
        assertEquals(20,K.environment().biomeTemperature(0));
        assertEquals(60,K.environment().biomeTemperature(99));
        assertEquals(10,K.environment().biomeTemperature(-99));
    }
}
