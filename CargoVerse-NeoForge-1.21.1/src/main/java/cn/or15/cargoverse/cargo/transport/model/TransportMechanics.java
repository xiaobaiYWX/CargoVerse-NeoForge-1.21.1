package cn.or15.cargoverse.cargo.transport.model;

/** Physical support tilt, independent of endpoint-velocity impact sampling. */
public final class TransportMechanics {
    private TransportMechanics() {}
    public record Vector(double x,double y,double z) {
        public Vector { TransportProperties.finite(x); TransportProperties.finite(y); TransportProperties.finite(z); }
        public double length() { return Math.hypot(Math.hypot(x,y),z); }
    }
    /** Zero/unknown gravity gives no reference up, not an invented zero tilt. */
    public static Double tilt(Vector supportUp, Vector gravity) {
        double upLength = supportUp.length(), gravityLength = gravity.length();
        if (upLength < 1e-12 || gravityLength < 1e-12) return null;
        double cosine = -(supportUp.x() * gravity.x() + supportUp.y() * gravity.y() + supportUp.z() * gravity.z())
            / upLength / gravityLength;
        return Math.toDegrees(Math.acos(Math.clamp(cosine, -1, 1)));
    }
}
