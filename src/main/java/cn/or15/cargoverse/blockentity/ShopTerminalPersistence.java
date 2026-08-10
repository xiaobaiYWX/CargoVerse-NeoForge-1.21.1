package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Current NBT representation of a shop terminal. */
final class ShopTerminalPersistence {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private ShopTerminalPersistence() {}

    static void save(CompoundTag tag, HolderLookup.Provider registries, State state) {
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("ShopDefinitionId", state.shopDefinitionId());
        tag.putString("TradePointId", state.tradePointId());
        tag.putString("CachedTradePointDefinitionId", state.cachedTradePointDefinitionId());
        tag.putInt("AppliedListCapacity", state.appliedListCapacity());
        ListTag visibleIds = new ListTag();
        state.visibleCommodityIds().forEach(id -> visibleIds.add(StringTag.valueOf(id)));
        tag.put("VisibleCommodityIds", visibleIds);
        ListTag output = new ListTag();
        state.pendingOutput().stream().filter(stack -> !stack.isEmpty())
            .forEach(stack -> output.add(stack.save(registries)));
        tag.put("PendingOutput", output);
    }

    static State load(CompoundTag tag, HolderLookup.Provider registries) {
        List<String> visibleIds = new ArrayList<>();
        for (Tag element : tag.getList("VisibleCommodityIds", Tag.TAG_STRING)) {
            String id = element.getAsString();
            if (!id.isBlank() && !visibleIds.contains(id)) visibleIds.add(id);
        }
        List<ItemStack> pendingOutput = new ArrayList<>();
        for (Tag element : tag.getList("PendingOutput", Tag.TAG_COMPOUND)) {
            if (element instanceof CompoundTag stackTag) ItemStack.parse(registries, stackTag).ifPresent(pendingOutput::add);
        }
        return new State(normalize(tag.getString("ShopDefinitionId"), 256),
            TradePointIds.normalize(tag.getString("TradePointId")),
            normalize(tag.getString("CachedTradePointDefinitionId"), 256),
            tag.contains("AppliedListCapacity", Tag.TAG_INT) ? Math.max(-1, tag.getInt("AppliedListCapacity")) : -1,
            List.copyOf(visibleIds), List.copyOf(pendingOutput));
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }

    record State(String shopDefinitionId, String tradePointId, String cachedTradePointDefinitionId,
                 int appliedListCapacity, List<String> visibleCommodityIds, List<ItemStack> pendingOutput) {}
}
