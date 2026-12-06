package cn.or15.cargoverse.client.effect.animation;

/** Corrects Create's time * RPM phase without losing the angle when RPM changes. */
public final class ContinuousRotationPhase {
    private double offset;

    public void changeSpeed(double time, float previousSpeed, float nextSpeed) {
        // At this instant, oldTimeAngle + oldOffset == newTimeAngle + newOffset.
        offset = wrap(offset + time * (previousSpeed - (double) nextSpeed) * 0.3D);
    }

    public float angleDegrees(double time, float speed, float positionOffset) {
        return (float) wrap(time * speed * 0.3D + offset + positionOffset);
    }

    public float offsetDegrees() { return (float) offset; }

    public float offsetForClock(double referenceTime, double rendererTime,
                                float trackedSpeed, float instanceSpeed) {
        double ratio = trackedSpeed == 0 ? 1 : instanceSpeed / trackedSpeed;
        return (float) wrap(offset * ratio + (referenceTime - rendererTime) * instanceSpeed * 0.3D);
    }

    private static double wrap(double degrees) { return degrees % 360.0D; }
}
