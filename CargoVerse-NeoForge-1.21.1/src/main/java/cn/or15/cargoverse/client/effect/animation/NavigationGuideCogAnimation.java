package cn.or15.cargoverse.client.effect.animation;

/** Initial/untracked Create clock; subsequent output RPM changes use ContinuousRotationPhase. */
public final class NavigationGuideCogAnimation {
    public static float angleDegrees(float renderTime, float outputSpeed, float positionOffset) {
        return (renderTime * outputSpeed * 3.0F / 10.0F + positionOffset) % 360.0F;
    }

    private NavigationGuideCogAnimation() {}
}
