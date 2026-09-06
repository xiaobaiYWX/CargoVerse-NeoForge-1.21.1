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
    double durability,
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
        String containerDefinitionId, CargoContainerSnapshot container, double durability,
        CargoLoad load, CargoPhysicalState physical, String status, String invalidReason,
        long createdGameTime, long statusSinceEpochMillis, BlockPos sourceTerminal) {
        this(containerId, ownerId, instanceId, containerDefinitionId, container, durability,
            load, physical, status, invalidReason, createdGameTime, statusSinceEpochMillis,
            sourceTerminal, false);
    }

    public CargoContainerInstance {
        containerId = Math.max(0L, containerId);
        ownerId = ownerId == null ? NIL_UUID : ownerId;
        instanceId = safe(instanceId);
        containerDefinitionId = safe(containerDefinitionId);
        container = container == null ? CargoContainerSnapshot.EMPTY : container;
        durability = Math.min(container.maxDurability(), finite(durability));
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
    public double totalMass() { return container.emptyMass() + (hasCargo() ? load.cargoMass() : 0.0D); }
    public double maxDurability() { return container.maxDurability(); }

    public CargoContainerInstance withStatus(String status, String reason) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, durability, load, physical, status, reason, createdGameTime,
            statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withStatusSince(long epochMillis) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, durability, load, physical, status, invalidReason,
            createdGameTime, epochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withLoad(CargoLoad load) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, durability, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withContainer(CargoContainerSnapshot container) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, durability, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    public CargoContainerInstance withPhysical(CargoPhysicalState physical) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, durability, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
