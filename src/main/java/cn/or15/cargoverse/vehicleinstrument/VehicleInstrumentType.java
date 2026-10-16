package cn.or15.cargoverse.vehicleinstrument;

/** Dial module kinds plus the separate mass/lift housing, not a common vehicle-data adapter. */
public enum VehicleInstrumentType {
    COMPASS("vehicle_compass"),
    ATTITUDE("vehicle_attitude_indicator"),
    VERTICAL_SPEED("vehicle_vertical_speed_indicator"),
    TRACK_DEVIATION("vehicle_track_deviation_indicator"),
    SPEED("vehicle_speedometer"),
    AIR_PRESSURE("vehicle_barometer"),
    LOAD("vehicle_load_meter");

    private final String id;

    VehicleInstrumentType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public boolean needsVelocity() {
        return this == VERTICAL_SPEED || this == TRACK_DEVIATION || this == SPEED;
    }

    public boolean isModule() { return this != LOAD; }

    public static VehicleInstrumentType byId(String id) {
        for (var type : values()) if (type.id.equals(id)) return type;
        return null;
    }
}
