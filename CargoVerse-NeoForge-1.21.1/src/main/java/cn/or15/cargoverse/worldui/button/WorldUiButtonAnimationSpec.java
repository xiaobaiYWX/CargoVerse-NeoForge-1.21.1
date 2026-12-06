package cn.or15.cargoverse.worldui.button;

/** Shared visual timing and optional local-model travel for a physical button. */
public record WorldUiButtonAnimationSpec(double pressSeconds,
                                         double releaseSeconds,
                                         double modelTravelMcpx,
                                         int cooldownTicks,
                                         net.minecraft.resources.ResourceLocation pressSound,
                                         boolean pressFill) {
    public static final WorldUiButtonAnimationSpec DEFAULT =
        new WorldUiButtonAnimationSpec(0.04D, 0.08D, 1.0D);

    public WorldUiButtonAnimationSpec(double pressSeconds, double releaseSeconds, double modelTravelMcpx) {
        this(pressSeconds, releaseSeconds, modelTravelMcpx, 0, null);
    }

    public WorldUiButtonAnimationSpec(double pressSeconds, double releaseSeconds, double modelTravelMcpx,
                                     int cooldownTicks, net.minecraft.resources.ResourceLocation pressSound) {
        this(pressSeconds, releaseSeconds, modelTravelMcpx, cooldownTicks, pressSound, true);
    }

    public WorldUiButtonAnimationSpec {
        requireRange("cooldownTicks", cooldownTicks, 0, 60);
        requireRange("pressSeconds", pressSeconds, 0.01D, 1.0D);
        requireRange("releaseSeconds", releaseSeconds, 0.01D, 2.0D);
        requireRange("modelTravelMcpx", modelTravelMcpx, 0.0D, 8.0D);
    }

    public double totalSeconds() {
        return this.pressSeconds + this.releaseSeconds;
    }

    /** Physical momentary buttons act at full depression; state-driven switches stay immediate. */
    public int actionDelayTicks() {
        return modelTravelMcpx > 0 ? (int) Math.ceil(pressSeconds * 20.0D) : 0;
    }

    private static void requireRange(String name, double value,
                                     double minimum, double maximum) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be within "
                + minimum + ".." + maximum);
        }
    }
}
