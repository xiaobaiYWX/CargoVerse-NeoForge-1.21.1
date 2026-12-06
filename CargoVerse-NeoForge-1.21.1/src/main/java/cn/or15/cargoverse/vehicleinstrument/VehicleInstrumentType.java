package cn.or15.cargoverse.vehicleinstrument;

public enum VehicleInstrumentType {
    COMPASS("vehicle_compass"),
    ATTITUDE("vehicle_attitude_indicator"),
    VERTICAL_SPEED("vehicle_vertical_speed_indicator"),
    TRACK_DEVIATION("vehicle_track_deviation_indicator"),
    ALTITUDE("vehicle_speedometer"), // Retain the existing module/item ID; its new purpose is altitude.
    SPEED_MPS("vehicle_speedometer_mps"),
    SPEED_KPH("vehicle_speedometer_kph"),
    SPEED_KNOTS("vehicle_speedometer_knots"),
    AIR_PRESSURE("vehicle_barometer");

    private final String id;

    VehicleInstrumentType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public boolean needsVelocity() {
        return this == VERTICAL_SPEED || this == TRACK_DEVIATION || isSpeedometer();
    }

    public boolean isSpeedometer() { return this == SPEED_MPS || this == SPEED_KPH || this == SPEED_KNOTS; }

    public static VehicleInstrumentType byId(String id) {
        for (var type : values()) if (type.id.equals(id)) return type;
        return null;
    }
}
