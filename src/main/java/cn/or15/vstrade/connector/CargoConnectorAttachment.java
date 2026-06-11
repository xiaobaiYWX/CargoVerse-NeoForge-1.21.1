package cn.or15.vstrade.connector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ShipPhysicsListener;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.core.impl.game.ships.PhysShipImpl;
import org.valkyrienskies.mod.api.ValkyrienSkies;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public final class CargoConnectorAttachment implements ShipPhysicsListener {
    private transient volatile java.util.List<ConnectorPair> activePairs;
    private transient ConnectorForceApplier forceApplier;

    public CargoConnectorAttachment() {
        initTransientState();
    }

    @Override
    public void physTick(@NotNull PhysShip physShip, @NotNull PhysLevel physLevel) {
        initTransientState();
        PhysShipImpl localShip = (PhysShipImpl) physShip;
        var pairs = this.activePairs;
        if (pairs.isEmpty()) {
            return;
        }
        var localTransform = localShip.getTransform();
        if (localTransform == null) {
            return;
        }
        ConnectorConfig config = ConnectorConfigReloadListener.INSTANCE.get();
        this.forceApplier.apply(pairs, localShip, localTransform, config);
    }

    public void replacePairs(java.util.Collection<ConnectorPair> pairs) {
        initTransientState();
        if (pairs == null || pairs.isEmpty()) {
            this.activePairs = java.util.List.of();
            return;
        }
        this.activePairs = java.util.List.copyOf(pairs);
    }

    public static CargoConnectorAttachment getOrCreateAsAttachment(Level level, LoadedServerShip ship) {
        CargoConnectorAttachment attachment = ship.getAttachment(CargoConnectorAttachment.class);
        if (attachment == null) {
            attachment = new CargoConnectorAttachment();
            ship.setAttachment(attachment);
        }
        return attachment;
    }

    public static CargoConnectorAttachment get(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        var ship = VSGameUtilsKt.getLoadedShipManagingPos(level, pos);
        return ship instanceof LoadedServerShip loadedServerShip ? getOrCreateAsAttachment(level, loadedServerShip) : null;
    }

    public static void ensureAttachmentExists(Level level, LoadedServerShip ship) {
        getOrCreateAsAttachment(level, ship);
    }

    public static void ensureAttachmentExists(Level level, BlockPos pos) {
        get(level, pos);
    }

    private void initTransientState() {
        if (this.activePairs == null) {
            this.activePairs = java.util.List.of();
        }
        if (this.forceApplier == null) {
            this.forceApplier = new ConnectorForceApplier();
        }
    }

}
