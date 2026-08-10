package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class CargoAffixRuntime {
    private CargoRuntimeSavedData.Entry entry;
    private final CompoundTag affixState;
    private boolean changed;

    public CargoAffixRuntime(CargoRuntimeSavedData.Entry entry) {
        this.entry = entry;
        this.affixState = entry.affixState().copy();
    }

    public CargoRuntimeSavedData.Entry entry() {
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
        CompoundTag safeState = state == null ? new CompoundTag() : state.copy();
        if (this.affixState.contains(key, Tag.TAG_COMPOUND) && this.affixState.getCompound(key).equals(safeState)) {
            return;
        }
        this.affixState.put(key, safeState);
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

    public void updateEntry(CargoRuntimeSavedData.Entry entry) {
        this.entry = entry;
        this.changed = true;
    }
}
