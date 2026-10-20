package cn.or15.cargoverse.cargo.transport;

/** Fixed integer item loss, never a percentage or a fractional integrity value. */
public record CargoLossSchedule(long protectionTicks, long intervalTicks, int itemsPerInterval) {
    public CargoLossSchedule {
        if (protectionTicks < 0 || intervalTicks <= 0 || itemsPerInterval <= 0) {
            throw new IllegalArgumentException("Invalid cargo loss schedule");
        }
    }

    public CargoLossClock start(long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative game time");
        return new CargoLossClock(this, gameTime, 0);
    }
}
