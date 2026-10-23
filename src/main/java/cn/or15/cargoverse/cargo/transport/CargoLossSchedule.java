package cn.or15.cargoverse.cargo.transport;

/** Fixed integer native-amount loss, never trade steps, percentages or fractional integrity. */
public record CargoLossSchedule(long protectionTicks, long intervalTicks, int amountPerInterval) {
    public CargoLossSchedule {
        if (protectionTicks < 0 || intervalTicks <= 0 || amountPerInterval <= 0) {
            throw new IllegalArgumentException("Invalid cargo loss schedule");
        }
    }

    public CargoLossClock start(long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative game time");
        return new CargoLossClock(this, gameTime, 0);
    }
}
