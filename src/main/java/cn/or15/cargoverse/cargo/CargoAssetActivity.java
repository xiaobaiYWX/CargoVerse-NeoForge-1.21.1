package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;

/** Wall-clock retention of the whole asset; cargo/container validity is deliberately irrelevant. */
public record CargoAssetActivity(long unloadedSince, long ownerLastOnline) {
    public CargoAssetActivity observe(long now, boolean unloaded, boolean ownerOnline) {
        return new CargoAssetActivity(unloaded ? (unloadedSince > 0 ? unloadedSince : now) : 0,
            ownerOnline || ownerLastOnline <= 0 ? now : ownerLastOnline);
    }

    public boolean expired(long now, long unloadedRetention, long offlineRetention) {
        return elapsed(now, unloadedSince, unloadedRetention)
            || elapsed(now, ownerLastOnline, offlineRetention);
    }

    private static boolean elapsed(long now, long since, long retention) {
        return retention > 0 && since > 0 && now >= since && now - since >= retention;
    }

    CompoundTag encode() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("UnloadedSince", unloadedSince);
        tag.putLong("OwnerLastOnline", ownerLastOnline);
        return tag;
    }

    static CargoAssetActivity decode(CompoundTag tag) {
        return new CargoAssetActivity(Math.max(0, tag.getLong("UnloadedSince")),
            Math.max(0, tag.getLong("OwnerLastOnline")));
    }
}
