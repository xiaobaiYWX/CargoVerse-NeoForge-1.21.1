package cn.or15.cargoverse.cargo.transport.model;

/** Actual cargo-facing conditions, not a fixed list of container ability grades. Null means unknown. */
public record TransportInteriorState(Double temperature, Double pressure, Double humidity,
                                     Integer light, Structure structure) {
    public static final TransportInteriorState UNKNOWN = new TransportInteriorState(null, null, null, null, Structure.UNKNOWN);

    public TransportInteriorState {
        if (temperature != null) TransportProperties.finite(temperature);
        if (pressure != null) {
            TransportProperties.finite(pressure);
            if (pressure < 0) throw new IllegalArgumentException("Negative internal pressure");
        }
        if (humidity != null) {
            TransportProperties.finite(humidity);
            if (humidity < 0 || humidity > 100) throw new IllegalArgumentException("Humidity outside 0..100");
        }
        if (light != null) TransportProperties.level(light, 0, 15);
        java.util.Objects.requireNonNull(structure);
    }

    /** Mechanical readings are independent: orientation control must not erase velocity changes. */
    public record Structure(Double velocityChange, Double tiltDegrees) {
        public static final Structure UNKNOWN = new Structure(null, null);
        public Structure {
            if (velocityChange != null) {
                TransportProperties.finite(velocityChange);
                if (velocityChange < 0) throw new IllegalArgumentException("Negative velocity change magnitude");
            }
            if (tiltDegrees != null) {
                TransportProperties.finite(tiltDegrees);
                if (tiltDegrees < 0 || tiltDegrees > 180) throw new IllegalArgumentException("Tilt outside 0..180 degrees");
            }
        }
    }

    /** Instantaneous light/mechanical data cannot survive a pause as current observations. */
    public TransportInteriorState paused() {
        return new TransportInteriorState(temperature, pressure, humidity, null, Structure.UNKNOWN);
    }
}
