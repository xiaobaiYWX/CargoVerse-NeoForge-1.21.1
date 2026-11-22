package cn.or15.cargoverse.cargo.transport.model;

/** A loaded observation at the actual world reference point. Null means unknown, never zero. */
public record TransportObservation(long tick, String continuityKey, Double climate, Double legacyPressure,
                                   Boolean waterContact, Integer brightness, ImpactEvent impact,
                                   Double supportTiltDegrees, Double worldY, Boolean raining) {
    public Boolean wet() {
        if (Boolean.TRUE.equals(raining) || Boolean.TRUE.equals(waterContact)) return true;
        return raining == null || waterContact == null ? null : Boolean.FALSE;
    }
    public static final int MAX_WINDOW_TICKS = 20;
    public TransportObservation {
        if (tick < 0 || continuityKey == null || continuityKey.isBlank()) throw new IllegalArgumentException("Observation identity/time required");
        if (climate != null) TransportProperties.finite(climate);
        if (legacyPressure != null) { TransportProperties.finite(legacyPressure); if (legacyPressure < 0) throw new IllegalArgumentException("Negative pressure sample"); }
        if (brightness != null) TransportProperties.level(brightness, 0, 15);
        if (worldY != null) TransportProperties.finite(worldY);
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
