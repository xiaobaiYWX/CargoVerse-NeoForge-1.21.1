package cn.or15.cargoverse.cargo.transport.model;

/** Transient light and tilt after the container's protection is applied. Null means unknown. */
public record TransportInteriorState(Integer light, Double tiltDegrees) {
    public static final TransportInteriorState UNKNOWN = new TransportInteriorState(null, null);

    public TransportInteriorState {
        if (light != null) TransportProperties.level(light, 0, 15);
        validateTilt(tiltDegrees);
    }

    static void validateTilt(Double degrees) {
        if (degrees != null && (!Double.isFinite(degrees) || degrees < 0 || degrees > 180))
            throw new IllegalArgumentException("Tilt outside 0..180 degrees");
    }
}
