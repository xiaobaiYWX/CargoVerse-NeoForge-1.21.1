package cn.or15.cargoverse.cargo.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;

/** First-release safety boundary, not a claim to inspect every mod's private storage format. */
public final class ItemCargoAdmission {
    private static final int MAX_STORAGE_SLOTS = 1_024;

    private ItemCargoAdmission() {}

    public static void requirePackable(ItemStack stack, cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy policy) {
        if(policy == cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.BLOCKED)
            throw new ItemCargoAdmissionException("unsupported_item");
        if (stack == null || stack.isEmpty()) throw new ItemCargoAdmissionException("empty_input");
        if(policy == cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.EMPTY_STORAGE) ItemStorageAdapters.requireEmpty(stack);
        requirePackable(stack);
    }

    public static void requirePackable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) throw new ItemCargoAdmissionException("empty_input");
        if (stack.has(DataComponents.CONTAINER_LOOT)) throw new ItemCargoAdmissionException("deferred_contents");
        if (stack.has(DataComponents.BUCKET_ENTITY_DATA) || stack.has(DataComponents.ENTITY_DATA))
            throw new ItemCargoAdmissionException("contained_creatures");
        if (stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .nonEmptyItems().iterator().hasNext()
            || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty()
            || stack.has(DataComponents.CONTAINER_LOOT)
            || stack.has(DataComponents.BUCKET_ENTITY_DATA)
            || stack.has(DataComponents.ENTITY_DATA)
            || hasNestedBlockEntityContents(stack)) {
            throw new ItemCargoAdmissionException("contained_items");
        }
        var inventory = stack.getCapability(Capabilities.ItemHandler.ITEM);
        if (inventory != null) {
            int slots = inventory.getSlots();
            if (slots < 0 || slots > MAX_STORAGE_SLOTS) {
                throw new ItemCargoAdmissionException("unverifiable_storage");
            }
            for (int slot = 0; slot < slots; slot++) {
                if (!inventory.getStackInSlot(slot).isEmpty()) {
                    throw new ItemCargoAdmissionException("contained_items");
                }
            }
        }
        var fluids = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (fluids != null) {
            int tanks = fluids.getTanks();
            if (tanks < 0 || tanks > MAX_STORAGE_SLOTS) {
                throw new ItemCargoAdmissionException("unverifiable_storage");
            }
            for (int tank = 0; tank < tanks; tank++) {
                if (!fluids.getFluidInTank(tank).isEmpty()) {
                    throw new ItemCargoAdmissionException("contained_fluid");
                }
            }
        }
    }

    private static boolean hasNestedBlockEntityContents(ItemStack stack) {
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) return false;
        var tag = data.copyTag();
        // Preserve unrelated block-entity state (sign text, colors, etc.); reject known stored contents.
        if (tag.contains("LootTable")) return true;
        for (String field : new String[]{"Items", "items", "RecordItem", "Book", "item"}) {
            var value = tag.get(field);
            if (value instanceof net.minecraft.nbt.ListTag list && !list.isEmpty()
                || value instanceof net.minecraft.nbt.CompoundTag item && !item.isEmpty()) return true;
        }
        return false;
    }
}
