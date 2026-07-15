package cn.or15.vstrade.admin;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.vstrade.maintenance.SavedDataLimits;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class CaroverseAdminModeSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_admin_mode";

    private final Set<UUID> enabledPlayers = new HashSet<>();

    public static CaroverseAdminModeSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CaroverseAdminModeSavedData::new, CaroverseAdminModeSavedData::load),
            DATA_NAME
        );
    }

    public static CaroverseAdminModeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CaroverseAdminModeSavedData data = new CaroverseAdminModeSavedData();
        ListTag list = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = list.get(i);
            if (element instanceof CompoundTag playerTag && playerTag.hasUUID("PlayerId")) {
                data.enabledPlayers.add(playerTag.getUUID("PlayerId"));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag list = new ListTag();
        for (UUID playerId : this.enabledPlayers) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("PlayerId", playerId);
            list.add(playerTag);
        }
        tag.put("Players", list);
        return tag;
    }

    public boolean isEnabled(UUID playerId) {
        return playerId != null && this.enabledPlayers.contains(playerId);
    }

    public void setEnabled(UUID playerId, boolean enabled) {
        if (playerId == null) {
            return;
        }
        boolean changed = enabled ? this.enabledPlayers.add(playerId) : this.enabledPlayers.remove(playerId);
        if (changed) {
            setDirty();
        }
    }
}
