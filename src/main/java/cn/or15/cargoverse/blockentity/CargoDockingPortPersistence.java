package cn.or15.cargoverse.blockentity;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** NBT codec for the persistent portions of a docking port. */
final class CargoDockingPortPersistence {
    private static final String SEARCH_TICKS = "SearchTicksRemaining";
    private static final String REDSTONE_POWERED = "RedstonePowered";
    private static final String FIRST_ITEM = "DockingGroupItemFirst";
    private static final String SECOND_ITEM = "DockingGroupItemSecond";
    private static final String LEGACY_ITEM = "DockingGroupItem";
    private static final String RESTORE_ENDPOINT = "RestoreEndpoint";

    private CargoDockingPortPersistence() {
    }

    static void write(CompoundTag tag, HolderLookup.Provider registries,
                      boolean activeConnector, CargoDockingStateMachine state,
                      CargoDockingGroupInventory inventory,
                      CargoDockingEndpointIdentity restoreEndpoint) {
        if (state.searchTicksRemaining() > 0) tag.putInt(SEARCH_TICKS, state.searchTicksRemaining());
        tag.putBoolean(REDSTONE_POWERED, state.redstonePowered());
        if (activeConnector && !inventory.get(true).isEmpty()) {
            tag.put(FIRST_ITEM, inventory.get(true).save(registries));
        }
        if (activeConnector && !inventory.get(false).isEmpty()) {
            tag.put(SECOND_ITEM, inventory.get(false).save(registries));
        }
        if (activeConnector && restoreEndpoint != null) {
            tag.put(RESTORE_ENDPOINT, restoreEndpoint.toTag());
        }
    }

    static void read(CompoundTag tag, HolderLookup.Provider registries,
                     boolean activeConnector, CargoDockingStateMachine state,
                     CargoDockingGroupInventory inventory,
                     CargoDockingRestorer restorer) {
        state.load(tag.getInt(SEARCH_TICKS), tag.getBoolean(REDSTONE_POWERED));
        ItemStack first = activeConnector
            ? ItemStack.parseOptional(registries, tag.getCompound(FIRST_ITEM)) : ItemStack.EMPTY;
        ItemStack second = activeConnector
            ? ItemStack.parseOptional(registries, tag.getCompound(SECOND_ITEM)) : ItemStack.EMPTY;
        if (activeConnector && first.isEmpty() && tag.contains(LEGACY_ITEM)) {
            first = ItemStack.parseOptional(registries, tag.getCompound(LEGACY_ITEM));
        }
        inventory.load(first, second);
        restorer.load(activeConnector && tag.contains(RESTORE_ENDPOINT, net.minecraft.nbt.Tag.TAG_COMPOUND)
            ? CargoDockingEndpointIdentity.fromTag(tag.getCompound(RESTORE_ENDPOINT)) : null);
    }
}
