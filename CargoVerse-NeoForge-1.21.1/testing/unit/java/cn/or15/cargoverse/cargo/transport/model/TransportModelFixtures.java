package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.JsonParser;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Mode.*;

final class TransportModelFixtures {
    static final TransportCapabilities.Settings OFF = new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF, 15);
    static TransportProperties properties(String json) { return TransportJson.properties(JsonParser.parseString(json).getAsJsonObject(), "test:material.transport"); }
    static TransportSnapshot snapshot(TransportProperties p) { return snapshot(p, TransportCapabilities.NONE); }
    static TransportSnapshot snapshot(TransportProperties p, TransportCapabilities c) {
        var thermal = c.thermalControlLevel() == 0 ? null : new TransportCapabilities.ThermalControl(
            java.util.Set.of(COOLING, HEATING, AUTOMATIC), 0, 80, OFF);
        return new TransportSnapshot(1, p, c, thermal, TransportCalibration.DEFAULT);
    }
    static TransportObservation observation(long tick, Double temperature, Double pressure, Boolean water, Integer light, Boolean motion) {
        return new TransportObservation(tick, "test-world:vehicle-1", temperature, pressure, water, light, new TransportObservation.ImpactEvent(0, 0), null, null, null);
    }
    static TransportObservation at(long tick) { return observation(tick, 40.0, 1.0, false, 0, false); }
    static TransportState internal(TransportObservation baseline, double temperature, Double pressure) {
        return new TransportState(TransportInteriorState.UNKNOWN, 0, Map.of(), 0, false, baseline);
    }
    static TransportProperties.Loss loss(long interval, int amount) { return new TransportProperties.Loss(0, interval, amount); }
}
