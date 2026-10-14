package cn.or15.cargoverse.player;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Map;

/** Immutable server-authored snapshot displayed by the shipping profile GUI. */
public record PlayerShippingProfileViewData(
    boolean registered,
    UUID playerId,
    String driverName,
    String licenseId,
    String registeredPort,
    String licenseType,
    long registeredAtEpochMillis,
    long licenseValidUntilEpochMillis,
    String licenseLevel,
    double licenseProgressRatio,
    int remainingDispatchPoints,
    PlayerShippingProfileRadarData radarData,
    List<PlayerShippingProfileCargoContainerData> cargoContainers,
    PlayerShippingProfileCargoContainerData starterContainer,
    List<PlayerShippingProfileManufacturerData> manufacturers,
    PlayerCareerStatisticsViewData careerStatistics,
    Map<String, Long> cargoUnits
) {
    public static final int MAX_TEXT_LENGTH = 64;

    public PlayerShippingProfileViewData(
        boolean registered, UUID playerId, String driverName, String licenseId,
        String registeredPort, String licenseType,
        long registeredAtEpochMillis, long licenseValidUntilEpochMillis,
        String licenseLevel, double licenseProgressRatio,
        int remainingDispatchPoints, PlayerShippingProfileRadarData radarData,
        List<PlayerShippingProfileCargoContainerData> cargoContainers) {
        this(registered, playerId, driverName, licenseId, registeredPort,
            licenseType, registeredAtEpochMillis,
            licenseValidUntilEpochMillis, licenseLevel, licenseProgressRatio,
            remainingDispatchPoints, radarData, cargoContainers, null,
            List.of(), PlayerCareerStatisticsViewData.EMPTY);
    }

    public PlayerShippingProfileViewData(
        boolean registered, UUID playerId, String driverName, String licenseId,
        String registeredPort, String licenseType, long registeredAtEpochMillis,
        long licenseValidUntilEpochMillis, String licenseLevel,
        double licenseProgressRatio, int remainingDispatchPoints,
        PlayerShippingProfileRadarData radarData,
        List<PlayerShippingProfileCargoContainerData> cargoContainers,
        PlayerShippingProfileCargoContainerData starterContainer,
        List<PlayerShippingProfileManufacturerData> manufacturers,
        PlayerCareerStatisticsViewData careerStatistics) {
        this(registered, playerId, driverName, licenseId, registeredPort,
            licenseType, registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints, radarData,
            cargoContainers, starterContainer, manufacturers, careerStatistics, Map.of());
    }

    public PlayerShippingProfileViewData {
        playerId = Objects.requireNonNull(playerId, "playerId");
        driverName = normalize(driverName);
        licenseId = normalize(licenseId);
        registeredPort = normalize(registeredPort);
        licenseType = normalize(licenseType);
        licenseLevel = normalize(licenseLevel);
        registeredAtEpochMillis = Math.max(0L, registeredAtEpochMillis);
        licenseValidUntilEpochMillis = Math.max(0L,
            licenseValidUntilEpochMillis);
        licenseProgressRatio = Double.isFinite(licenseProgressRatio)
            ? Math.max(0.0D, Math.min(1.0D, licenseProgressRatio)) : 0.0D;
        remainingDispatchPoints = Math.max(0, remainingDispatchPoints);
        radarData = Objects.requireNonNullElse(radarData,
            PlayerShippingProfileRadarData.EMPTY);
        cargoContainers = cargoContainers == null ? List.of()
            : List.copyOf(cargoContainers.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(
                        PlayerShippingProfileCargoContainerData::directoryOrder)
                    .thenComparingLong(
                        PlayerShippingProfileCargoContainerData::containerId))
                .limit(PlayerShippingProfileCargoContainerData.MAX_CONTAINERS)
                .toList());
        manufacturers = manufacturers == null ? List.of()
            : List.copyOf(manufacturers.stream().filter(Objects::nonNull)
                .limit(PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS)
                .toList());
        cargoUnits = cargoUnits == null ? Map.of() : Map.copyOf(cargoUnits);
        careerStatistics = Objects.requireNonNullElse(careerStatistics,
            PlayerCareerStatisticsViewData.EMPTY);
    }

    public static PlayerShippingProfileViewData unregistered(
        UUID playerId, String driverName) {
        return new PlayerShippingProfileViewData(false, playerId, driverName,
            "", "", "", 0L, 0L, "", 0.0D, 0,
            PlayerShippingProfileRadarData.EMPTY, List.of(), null, List.of(),
            PlayerCareerStatisticsViewData.EMPTY);
    }

    public PlayerShippingProfileViewData withCargoContainers(
        List<PlayerShippingProfileCargoContainerData> containers) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, registeredPort, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, containers, starterContainer, manufacturers,
            careerStatistics, cargoUnits);
    }

    public PlayerShippingProfileViewData withRegisteredPort(
        String issuingAuthority) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, issuingAuthority, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, cargoContainers, starterContainer, manufacturers,
            careerStatistics, cargoUnits);
    }

    public PlayerShippingProfileViewData withStarterContainer(
        PlayerShippingProfileCargoContainerData starter) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, registeredPort, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, cargoContainers, starter, manufacturers,
            careerStatistics, cargoUnits);
    }

    public PlayerShippingProfileViewData withManufacturers(
        List<PlayerShippingProfileManufacturerData> values) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, registeredPort, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, cargoContainers, starterContainer, values,
            careerStatistics, cargoUnits);
    }

    public PlayerShippingProfileViewData withCareerStatistics(
        PlayerCareerStatisticsViewData statistics) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, registeredPort, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, cargoContainers, starterContainer, manufacturers,
            statistics, cargoUnits);
    }

    public PlayerShippingProfileViewData withCargoUnits(Map<String, Long> units) {
        return new PlayerShippingProfileViewData(registered, playerId,
            driverName, licenseId, registeredPort, licenseType,
            registeredAtEpochMillis, licenseValidUntilEpochMillis,
            licenseLevel, licenseProgressRatio, remainingDispatchPoints,
            radarData, cargoContainers, starterContainer, manufacturers,
            careerStatistics, units);
    }

    private static String normalize(String value) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= MAX_TEXT_LENGTH
            ? safe : safe.substring(0, MAX_TEXT_LENGTH);
    }
}
