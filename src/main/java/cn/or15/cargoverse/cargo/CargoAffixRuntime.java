package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Mutation context for cargo-load affixes; losses remove native amounts, never trade steps. */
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

    public void damageAmount(int count) {
        if(count <= 0 || load.isEmpty() || load.isInvalid()) return;
        load=load.withContent(load.content().removeAmount(Math.min(load.units(), count))).withAffixState(affixState);
        if(load.units()==0) load=CargoLoad.EMPTY;
        asset=asset.withLoad(load);
        changed=true;
    }

    private boolean lossObserved;
    public void beginObservation() { lossObserved=false; }
    public void endObservation(CargoAffixDefinition definition) {
        String key="loss/"+definition.id();
        if(!lossObserved && affixState.contains(key)) {
            affixState.remove(key);
            load=load.withAffixState(affixState);
            asset=asset.withLoad(load);
            changed=true;
        }
    }

    /** Exposure uses sampled ticks only, never extrapolates unloaded environment or fractional items. */
    public void applyLoss(CargoAffixDefinition definition, int elapsedTicks) {
        lossObserved=true;
        if(load.isEmpty() || load.isInvalid()) return;
        int count=definition.paramAsInt("loss_count",0);
        if(count<=0) throw new IllegalStateException("Missing integer native cargo loss");
        if("fragile".equals(definition.type())) { damageAmount(count); return; }
        long interval=definition.paramAsInt("loss_interval_ticks",0);
        if(interval<=0) throw new IllegalStateException("Missing cargo loss interval");
        String key="loss/"+definition.id();
        long exposure=Math.clamp(affixState.getCompound(key).getLong("ExposureTicks"),0L,interval-1)+Math.max(0,elapsedTicks);
        long events=exposure/interval;
        CompoundTag state=new CompoundTag();
        state.putLong("ExposureTicks",exposure%interval);
        setAffixState(key,state);
        if(events>0) damageAmount((int)Math.min(load.units(),events*count));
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
