package cn.or15.cargoverse.blockentity;

record ShipSensorScanResult(
    long shipId,
    String slug,
    String rawSlug,
    String runtimeId,
    String ownerId,
    String presetId,
    String cargoType,
    String cargoLevel,
    double distance,
    double posX,
    double posY,
    double posZ,
    double velX,
    double velY,
    double velZ,
    double angVelX,
    double angVelY,
    double angVelZ,
    double rotX,
    double rotY,
    double rotZ,
    double rotW
) {
}
