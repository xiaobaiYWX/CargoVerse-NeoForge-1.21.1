package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class CargoAffixRuntime {
    private ShipTaskRuntimeSavedData.Entry entry;
    private final CompoundTag affixState;
    private boolean changed;

    public CargoAffixRuntime(ShipTaskRuntimeSavedData.Entry entry) {
        this.entry = entry;
        this.affixState = entry.affixState().copy();
    }

    public ShipTaskRuntimeSavedData.Entry entry() {
        return this.entry;
    }

    public CompoundTag affixState() {
        return this.affixState;
    }

    public boolean changed() {
        return this.changed;
    }

    public void setInvalid(String reason) {
        String safeReason = reason == null ? "" : reason;
        if (this.entry.isInvalid() && safeReason.equals(this.entry.invalidReason())) {
            return;
        }
        this.entry = this.entry.withStatus("invalid", safeReason).withAffixState(this.affixState);
        this.changed = true;
    }

    public void setAffixState(String key, CompoundTag state) {
        this.affixState.put(key, state == null ? new CompoundTag() : state.copy());
        this.entry = this.entry.withAffixState(this.affixState);
        this.changed = true;
    }

    public void damageIntegrity(double amount, String invalidReason) {
        if (amount <= 0.0D || this.entry.isInvalid()) {
            return;
        }
        double nextIntegrity = Math.max(0.0D, this.entry.integrity() - amount);
        this.entry = this.entry.withIntegrity(nextIntegrity, this.entry.maxIntegrity()).withAffixState(this.affixState);
        this.changed = true;
        if (nextIntegrity <= 0.0D) {
            setInvalid(invalidReason);
        }
    }

    public void destroyIntegrity(String invalidReason) {
        if (this.entry.isInvalid()) {
            return;
        }
        this.entry = this.entry.withIntegrity(0.0D, this.entry.maxIntegrity()).withAffixState(this.affixState);
        this.changed = true;
        setInvalid(invalidReason);
    }

    public CompoundTag getAffixState(String key) {
        return this.affixState.contains(key, Tag.TAG_COMPOUND) ? this.affixState.getCompound(key).copy() : new CompoundTag();
    }

    public void updateEntry(ShipTaskRuntimeSavedData.Entry entry) {
        this.entry = entry;
        this.changed = true;
    }
}
