package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;

import java.util.UUID;

/** The unified authoritative player-owned container asset. */
public record CargoContainerInstance(
    long containerId,
    UUID ownerId,
    String instanceId,
    String containerDefinitionId,
    CargoContainerSnapshot container,
    CargoLoad load,
    CargoPhysicalState physical,
    String status,
    String invalidReason,
    long createdGameTime,
    long statusSinceEpochMillis,
    BlockPos sourceTerminal,
    boolean starterContainer
) {
    private static final UUID NIL_UUID = new UUID(0L, 0L);

    public CargoContainerInstance(long containerId, UUID ownerId, String instanceId,
        String containerDefinitionId, CargoContainerSnapshot container,
        CargoLoad load, CargoPhysicalState physical, String status, String invalidReason,
        long createdGameTime, long statusSinceEpochMillis, BlockPos sourceTerminal) {
        this(containerId, ownerId, instanceId, containerDefinitionId, container,
            load, physical, status, invalidReason, createdGameTime, statusSinceEpochMillis,
            sourceTerminal, false);
    }

    public CargoContainerInstance {
        containerId = Math.max(0L, containerId);
        ownerId = ownerId == null ? NIL_UUID : ownerId;
        instanceId = safe(instanceId);
        containerDefinitionId = safe(containerDefinitionId);
        container = container == null ? CargoContainerSnapshot.EMPTY : container;
        load = load == null || load.isEmpty() ? CargoLoad.EMPTY : load;
        status = safe(status);
        invalidReason = safe(invalidReason);
        createdGameTime = Math.max(0L, createdGameTime);
        statusSinceEpochMillis = Math.max(0L, statusSinceEpochMillis);
        sourceTerminal = sourceTerminal == null ? BlockPos.ZERO : sourceTerminal.immutable();
    }

    public boolean isActive() { return status.isBlank() || "active".equalsIgnoreCase(status); }
    public boolean isInvalid() { return "invalid".equalsIgnoreCase(status); }
    public boolean hasCargo() { return !load.isEmpty(); }
    /** Stable UI label shared by scanners and cargo terminals. */
    public String displayName() {
        return container.displayName().isBlank()
            ? containerDefinitionId : container.displayName();
    }
    public double totalMass() { return container.emptyMass() + (hasCargo() ? load.cargoMass() : 0.0D); }

    public CargoContainerInstance withStatus(String status, String reason) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, reason, createdGameTime,
            statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withStatusSince(long epochMillis) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, epochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withLoad(CargoLoad load) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withContainer(CargoContainerSnapshot container) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withPhysical(CargoPhysicalState physical) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
