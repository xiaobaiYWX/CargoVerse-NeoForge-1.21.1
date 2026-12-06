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
    boolean starterContainer,
    cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings thermalSettings,
    long transportLoss,
    double lastDamagingImpactSpeed
) {
    private static final UUID NIL_UUID = new UUID(0L, 0L);

    public CargoContainerInstance(long containerId, UUID ownerId, String instanceId, String containerDefinitionId,
        CargoContainerSnapshot container, CargoLoad load, CargoPhysicalState physical, String status, String invalidReason,
        long createdGameTime, long statusSinceEpochMillis, BlockPos sourceTerminal, boolean starterContainer,
        cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings thermalSettings, long transportLoss) {
        this(containerId,ownerId,instanceId,containerDefinitionId,container,load,physical,status,invalidReason,
            createdGameTime,statusSinceEpochMillis,sourceTerminal,starterContainer,thermalSettings,transportLoss,0);
    }

    public CargoContainerInstance(long containerId, UUID ownerId, String instanceId, String containerDefinitionId,
        CargoContainerSnapshot container, CargoLoad load, CargoPhysicalState physical, String status, String invalidReason,
        long createdGameTime, long statusSinceEpochMillis, BlockPos sourceTerminal, boolean starterContainer,
        cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings thermalSettings) {
        this(containerId, ownerId, instanceId, containerDefinitionId, container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer, thermalSettings, 0);
    }

    public CargoContainerInstance(long containerId, UUID ownerId, String instanceId, String containerDefinitionId,
        CargoContainerSnapshot container, CargoLoad load, CargoPhysicalState physical, String status, String invalidReason,
        long createdGameTime, long statusSinceEpochMillis, BlockPos sourceTerminal, boolean starterContainer) {
        this(containerId,ownerId,instanceId,containerDefinitionId,container,load,physical,status,invalidReason,
            createdGameTime,statusSinceEpochMillis,sourceTerminal,starterContainer,null);
    }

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
        transportLoss = Math.max(0L, transportLoss);
        lastDamagingImpactSpeed = Double.isFinite(lastDamagingImpactSpeed) ? Math.max(0,lastDamagingImpactSpeed) : 0;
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
        if(load.content()!=null) {
            if(thermalSettings!=null && !thermalSettings.equals(load.content().session().settings()))
                throw new IllegalArgumentException("Asset settings must match its current transport session");
            thermalSettings=load.content().session().settings();
        }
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
            statusSinceEpochMillis, sourceTerminal, starterContainer, thermalSettings, transportLoss, lastDamagingImpactSpeed);
    }

    public CargoContainerInstance withStatusSince(long epochMillis) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, epochMillis, sourceTerminal, starterContainer, thermalSettings, transportLoss, lastDamagingImpactSpeed);
    }

    public CargoContainerInstance withLoad(CargoLoad load) {
        boolean loading = load != null && load.content()!=null && (load.units() > this.load.units()
            || this.load.content()==null || !load.identity().equals(this.load.identity()));
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer,
            load != null && load.content()!=null ? load.content().session().settings() : thermalSettings,
            loading ? 0 : transportLoss, loading ? 0 : lastDamagingImpactSpeed);
    }

    public CargoContainerInstance withContainer(CargoContainerSnapshot container) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer, thermalSettings, transportLoss, lastDamagingImpactSpeed);
    }

    public CargoContainerInstance withPhysical(CargoPhysicalState physical) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId,
            container, load, physical, status, invalidReason,
            createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer, thermalSettings, transportLoss, lastDamagingImpactSpeed);
    }

    /** Empty assets retain operating settings; loaded settings are bounded by the frozen support. */
    public CargoContainerInstance withThermalSettings(cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings settings) {
        java.util.Objects.requireNonNull(settings);
        CargoLoad updated=load;
        if(load.content()!=null) {
            var session=load.content().session(); session.rules().validate(settings);
            updated=load.withContent(load.content().withSession(new cn.or15.cargoverse.cargo.transport.model.TransportSession(
                session.rules(),settings,session.state(),session.impactSampler())));
        }
        return new CargoContainerInstance(containerId,ownerId,instanceId,containerDefinitionId,container,updated,physical,status,invalidReason,
            createdGameTime,statusSinceEpochMillis,sourceTerminal,starterContainer,settings,transportLoss,lastDamagingImpactSpeed);
    }

    public CargoContainerInstance withTransportLoss(long loss) {
        return new CargoContainerInstance(containerId, ownerId, instanceId, containerDefinitionId, container, load, physical,
            status, invalidReason, createdGameTime, statusSinceEpochMillis, sourceTerminal, starterContainer, thermalSettings, loss, lastDamagingImpactSpeed);
    }

    /** Only a committed cargo loss updates this reading; positive loading resets it through withLoad. */
    public CargoContainerInstance recordDamagingImpact(double speed) {
        if(!Double.isFinite(speed)||speed<=0||speed==lastDamagingImpactSpeed)return this;
        return new CargoContainerInstance(containerId,ownerId,instanceId,containerDefinitionId,container,load,physical,
            status,invalidReason,createdGameTime,statusSinceEpochMillis,sourceTerminal,starterContainer,thermalSettings,transportLoss,speed);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
