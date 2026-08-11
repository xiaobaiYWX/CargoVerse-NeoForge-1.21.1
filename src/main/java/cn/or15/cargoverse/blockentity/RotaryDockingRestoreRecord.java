package cn.or15.cargoverse.blockentity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Serialized logical connection identity; live Sable handles are rebuilt from it. */
record RotaryDockingRestoreRecord(RotaryDockingEndpointIdentity endpoint, Phase phase) {
    private static final String ENDPOINT = "Endpoint";
    private static final String PHASE = "Phase";

    RotaryDockingRestoreRecord {
        if (endpoint == null) throw new IllegalArgumentException("endpoint cannot be null");
        if (phase == null) throw new IllegalArgumentException("phase cannot be null");
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.put(ENDPOINT, this.endpoint.toTag());
        tag.putString(PHASE, this.phase.serializedName);
        return tag;
    }

    static RotaryDockingRestoreRecord fromTag(CompoundTag tag) {
        if (tag == null || !tag.contains(ENDPOINT, Tag.TAG_COMPOUND)) return null;
        RotaryDockingEndpointIdentity endpoint = RotaryDockingEndpointIdentity.fromTag(
            tag.getCompound(ENDPOINT));
        Phase phase = Phase.fromName(tag.getString(PHASE));
        return endpoint == null || phase == null ? null
            : new RotaryDockingRestoreRecord(endpoint, phase);
    }

    enum Phase {
        CANDIDATE("candidate"),
        CONNECTED("connected");

        private final String serializedName;

        Phase(String serializedName) {
            this.serializedName = serializedName;
        }

        private static Phase fromName(String name) {
            for (Phase phase : values()) {
                if (phase.serializedName.equals(name)) return phase;
            }
            return null;
        }
    }
}
