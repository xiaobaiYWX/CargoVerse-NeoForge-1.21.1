package cn.or15.vstrade.shop;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ShopPurchaseSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_shop_purchases";

    private final Map<Key, Integer> purchases = new HashMap<>();

    public static ShopPurchaseSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(ShopPurchaseSavedData::new, ShopPurchaseSavedData::load),
            DATA_NAME
        );
    }

    public static ShopPurchaseSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ShopPurchaseSavedData data = new ShopPurchaseSavedData();
        ListTag list = tag.getList("Purchases", Tag.TAG_COMPOUND);
        for (Tag element : list) {
            if (!(element instanceof CompoundTag entryTag) || !entryTag.hasUUID("PlayerId")) {
                continue;
            }
            Key key = new Key(
                entryTag.getUUID("PlayerId"),
                entryTag.getString("ShopId"),
                Math.max(0, entryTag.getInt("CommodityIndex"))
            );
            data.purchases.put(key, Math.max(0, entryTag.getInt("Count")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<Key, Integer> entry : this.purchases.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("PlayerId", entry.getKey().playerId());
            entryTag.putString("ShopId", entry.getKey().shopId());
            entryTag.putInt("CommodityIndex", entry.getKey().commodityIndex());
            entryTag.putInt("Count", Math.max(0, entry.getValue()));
            list.add(entryTag);
        }
        tag.put("Purchases", list);
        return tag;
    }

    public int getPurchased(UUID playerId, ResourceLocation shopId, int commodityIndex) {
        if (playerId == null || shopId == null || commodityIndex < 0) {
            return 0;
        }
        return Math.max(0, this.purchases.getOrDefault(new Key(playerId, shopId.toString(), commodityIndex), 0));
    }

    public void addPurchased(UUID playerId, ResourceLocation shopId, int commodityIndex, int count) {
        if (playerId == null || shopId == null || commodityIndex < 0 || count <= 0) {
            return;
        }
        Key key = new Key(playerId, shopId.toString(), commodityIndex);
        this.purchases.put(key, getPurchased(playerId, shopId, commodityIndex) + count);
        setDirty();
    }

    private record Key(UUID playerId, String shopId, int commodityIndex) {
    }
}
