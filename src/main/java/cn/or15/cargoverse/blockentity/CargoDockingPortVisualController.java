package cn.or15.cargoverse.blockentity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;

/** Owns persistence and client synchronization of passive-port animation state. */
final class CargoDockingPortVisualController {
    private static final String TAG = "PortVisualState";
    private final CargoDockingPortBlockEntity owner;
    private CargoDockingPortVisualState state = CargoDockingPortVisualState.READY;

    CargoDockingPortVisualController(CargoDockingPortBlockEntity owner) {
        this.owner = owner;
    }

    CargoDockingPortVisualState state() {
        return this.state;
    }

    void set(CargoDockingPortVisualState requested) {
        if (!this.owner.isPassivePort() || this.owner.getLevel() == null
            || this.owner.getLevel().isClientSide) return;
        CargoDockingPortVisualState next = requested == null
            ? CargoDockingPortVisualState.READY : requested;
        if (this.state == next) return;
        this.state = next;
        this.owner.setChanged();
        if (this.owner.getLevel() instanceof ServerLevel level) {
            ClientboundBlockEntityDataPacket packet = this.owner.getUpdatePacket();
            level.players().forEach(player -> player.connection.send(packet));
        }
    }

    void write(CompoundTag tag) {
        if (this.owner.isPassivePort()) tag.putString(TAG, this.state.serializedName());
    }

    void read(CompoundTag tag) {
        this.state = this.owner.isPassivePort()
            ? CargoDockingPortVisualState.fromSerialized(tag.getString(TAG))
            : CargoDockingPortVisualState.READY;
    }
}
