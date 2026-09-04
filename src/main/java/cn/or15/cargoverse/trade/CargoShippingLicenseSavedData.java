package cn.or15.cargoverse.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CargoShippingLicenseSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_shipping_license";

    private final Map<UUID, Integer> experienceByPlayer = new HashMap<>();

    public static CargoShippingLicenseSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CargoShippingLicenseSavedData::new, CargoShippingLicenseSavedData::load),
            DATA_NAME
        );
    }

    public static CargoShippingLicenseSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static CargoShippingLicenseSavedData load(CompoundTag tag) {
        CargoShippingLicenseSavedData data = new CargoShippingLicenseSavedData();
        ListTag list = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = list.get(i);
            if (!(element instanceof CompoundTag playerTag) || !playerTag.hasUUID("PlayerId")) {
                continue;
            }
            data.experienceByPlayer.put(playerTag.getUUID("PlayerId"), Math.max(0, playerTag.getInt("Experience")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Integer> entry : this.experienceByPlayer.entrySet()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("PlayerId", entry.getKey());
            playerTag.putInt("Experience", Math.max(0, entry.getValue()));
            list.add(playerTag);
        }
        tag.put("Players", list);
        return tag;
    }

    public int getExperience(UUID playerId) {
        return playerId == null ? 0 : Math.max(0, this.experienceByPlayer.getOrDefault(playerId, 0));
    }

    public void addExperience(UUID playerId, int amount) {
        if (playerId == null || amount <= 0) {
            return;
        }
        this.experienceByPlayer.put(playerId, (int) Math.min(Integer.MAX_VALUE, (long) getExperience(playerId) + amount));
        setDirty();
    }

    public void setExperience(UUID playerId, int experience) {
        if (playerId == null) {
            return;
        }
        int safeExperience = Math.max(0, experience);
        if (!this.experienceByPlayer.containsKey(playerId)
            || getExperience(playerId) != safeExperience) {
            this.experienceByPlayer.put(playerId, safeExperience);
            setDirty();
        }
    }

    public void resetExperience(UUID playerId) {
        if (playerId != null && this.experienceByPlayer.remove(playerId) != null) {
            setDirty();
        }
    }

    Runnable compensationFor(UUID playerId) {
        boolean present = playerId != null && this.experienceByPlayer.containsKey(playerId);
        int previous = getExperience(playerId);
        return () -> {
            if (playerId == null) return;
            if (present) this.experienceByPlayer.put(playerId, previous);
            else this.experienceByPlayer.remove(playerId);
            setDirty();
        };
    }
}
