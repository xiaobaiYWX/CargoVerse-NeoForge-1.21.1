package cn.or15.cargoverse.cargo.transport.model;

/** A loaded observation at the actual world reference point. Null means unknown, never zero. */
public record TransportObservation(long tick, String continuityKey, Double temperature, Double pressure,
                                   Boolean waterContact, Integer brightness, Boolean scatteringMotion,
                                   ImpactEvent impact, Double supportTiltDegrees, Double humidity) {
    public TransportObservation(long tick, String key, Double temperature, Double pressure,
                                Boolean water, Integer light, Boolean motion, ImpactEvent impact, Double tilt) {
        this(tick,key,temperature,pressure,water,light,motion,impact,tilt,null);
    }
    public TransportObservation(long tick, String key, Double temperature, Double pressure,
                                Boolean water, Integer light, Boolean motion, ImpactEvent impact) {
        this(tick, key, temperature, pressure, water, light, motion, impact, null);
    }
    public static final int MAX_WINDOW_TICKS = 20;
    public TransportObservation {
        if (tick < 0 || continuityKey == null || continuityKey.isBlank()) throw new IllegalArgumentException("Observation identity/time required");
        if (temperature != null) TransportProperties.finite(temperature);
        if (pressure != null) { TransportProperties.finite(pressure); if (pressure < 0) throw new IllegalArgumentException("Negative pressure sample"); }
        if (brightness != null) TransportProperties.level(brightness, 0, 15);
        if (humidity != null) {
            TransportProperties.finite(humidity);
            if (humidity < 0 || humidity > 100) throw new IllegalArgumentException("Humidity outside 0..100");
        }
        new TransportInteriorState.Structure(null, supportTiltDegrees);
    }
    public boolean follows(TransportObservation previous) {
        return previous != null && continuityKey.equals(previous.continuityKey) && tick > previous.tick
            && tick - previous.tick <= MAX_WINDOW_TICKS;
    }
    public record ImpactEvent(long sequence, double peak) {
        public ImpactEvent {
            if (sequence < 0 || sequence == 0 && peak != 0) throw new IllegalArgumentException("Invalid event sequence");
            TransportProperties.finite(peak); if (peak < 0) throw new IllegalArgumentException("Negative impact");
        }
    }
}
