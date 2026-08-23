package cn.or15.cargoverse.trademap;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Persistent random identity that prevents equal-seed worlds sharing client caches. */
public final class TradeMapWorldIdentitySavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_map_world_identity";
    private static final String WORLD_ID_TAG = "WorldId";
    private static final int DATA_VERSION = 1;

    private final UUID worldId;

    private TradeMapWorldIdentitySavedData(UUID worldId) {
        this.worldId = worldId;
    }

    public static TradeMapWorldIdentitySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(TradeMapWorldIdentitySavedData::create,
                TradeMapWorldIdentitySavedData::load), DATA_NAME);
    }

    private static TradeMapWorldIdentitySavedData create() {
        TradeMapWorldIdentitySavedData data =
            new TradeMapWorldIdentitySavedData(UUID.randomUUID());
        data.setDirty();
        return data;
    }

    public static TradeMapWorldIdentitySavedData load(
        CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("DataVersion") != DATA_VERSION
            || !tag.hasUUID(WORLD_ID_TAG)) return create();
        return new TradeMapWorldIdentitySavedData(tag.getUUID(WORLD_ID_TAG));
    }

    public UUID worldId() {
        return this.worldId;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        tag.putUUID(WORLD_ID_TAG, this.worldId);
        return tag;
    }
}
