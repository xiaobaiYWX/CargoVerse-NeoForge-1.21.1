package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Mutation context for cargo-load affixes. Container durability is intentionally inaccessible here. */
public final class CargoAffixRuntime {
    private CargoContainerInstance asset;
    private CargoLoad load;
    private final CompoundTag affixState;
    private boolean changed;

    public CargoAffixRuntime(CargoContainerInstance asset) {
        if (asset == null || !asset.hasCargo()) throw new IllegalArgumentException("Cargo load is required");
        this.asset = asset;
        this.load = asset.load();
        this.affixState = load.affixState();
    }

    public CargoContainerInstance asset() { return asset; }
    public CargoLoad load() { return load; }
    public CompoundTag affixState() { return affixState.copy(); }
    public boolean changed() { return changed; }

    public void setInvalid(String reason) {
        String safeReason = reason == null ? "" : reason;
        if (load.isInvalid() && safeReason.equals(load.invalidReason())) return;
        load = load.withAffixState(affixState).withStatus("invalid", safeReason);
        asset = asset.withLoad(load);
        changed = true;
    }

    public void setAffixState(String key, CompoundTag state) {
        CompoundTag safeState = state == null ? new CompoundTag() : state.copy();
        if (affixState.contains(key, Tag.TAG_COMPOUND) && affixState.getCompound(key).equals(safeState)) return;
        affixState.put(key, safeState);
        load = load.withAffixState(affixState);
        asset = asset.withLoad(load);
        changed = true;
    }

    public void damageIntegrity(double amount, String invalidReason) {
        if (amount <= 0.0D || load.isInvalid()) return;
        double next = Math.max(0.0D, load.integrity() - amount);
        load = load.withIntegrity(next).withAffixState(affixState);
        asset = asset.withLoad(load);
        changed = true;
        if (next <= 0.0D) setInvalid(invalidReason);
    }

    public void destroyIntegrity(String invalidReason) {
        if (load.isInvalid()) return;
        load = load.withIntegrity(0.0D).withAffixState(affixState);
        asset = asset.withLoad(load);
        changed = true;
        setInvalid(invalidReason);
    }

    public CompoundTag getAffixState(String key) {
        return affixState.contains(key, Tag.TAG_COMPOUND) ? affixState.getCompound(key).copy() : new CompoundTag();
    }

    public void updateAsset(CargoContainerInstance asset) {
        this.asset = asset;
        this.load = asset.load();
        this.changed = true;
    }
}
