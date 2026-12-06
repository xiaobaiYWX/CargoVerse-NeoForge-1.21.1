package cn.or15.cargoverse.blockentity;

import net.minecraft.nbt.CompoundTag;

/** Persistent band/channel selection, search state and logical restore endpoint. */
final class CargoDockingPortPersistence {
    private CargoDockingPortPersistence() {}

    static void write(CompoundTag tag, boolean activeConnector, CargoDockingStateMachine state,
                      int frequency, CargoDockingEndpointIdentity restoreEndpoint) {
        if (state.searchTicksRemaining() > 0) tag.putInt("SearchTicksRemaining", state.searchTicksRemaining());
        tag.putBoolean("RedstonePowered", state.redstonePowered());
        if (activeConnector) CargoDockingFrequency.write(tag, frequency);
        if (activeConnector && restoreEndpoint != null) tag.put("RestoreEndpoint", restoreEndpoint.toTag());
    }

    static int read(CompoundTag tag, boolean activeConnector,
                    CargoDockingStateMachine state, CargoDockingRestorer restorer) {
        state.load(tag.getInt("SearchTicksRemaining"), tag.getBoolean("RedstonePowered"));
        restorer.load(activeConnector && tag.contains("RestoreEndpoint", net.minecraft.nbt.Tag.TAG_COMPOUND)
            ? CargoDockingEndpointIdentity.fromTag(tag.getCompound("RestoreEndpoint")) : null);
        return activeConnector ? CargoDockingFrequency.read(tag) : 0;
    }
}
