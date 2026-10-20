package cn.or15.cargoverse.playertrade;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Server-thread slot journal for a validated Create vault; never a persistent inventory copy. */
public final class VaultItemTransfer {
    public static Receipt execute(IItemHandlerModifiable inventory, ItemStack template, int count, boolean insert) {
        if (count <= 0 || template.isEmpty()) throw new IllegalArgumentException("Invalid transfer");
        var changes = new ArrayList<Change>();
        int remaining = count;
        for (int slot = 0; slot < inventory.getSlots() && remaining > 0; slot++) {
            ItemStack before = inventory.getStackInSlot(slot).copy();
            if (!before.isEmpty() && !ItemStack.isSameItemSameComponents(before, template)) continue;
            int amount;
            ItemStack after;
            if (insert) {
                int limit = Math.min(inventory.getSlotLimit(slot), template.getMaxStackSize());
                amount = Math.min(remaining, Math.max(0, limit - before.getCount()));
                if (amount == 0 || !inventory.isItemValid(slot, template)
                    || !inventory.insertItem(slot, template.copyWithCount(amount), true).isEmpty()) continue;
                after = template.copyWithCount(before.getCount() + amount);
            } else {
                amount = Math.min(remaining, before.getCount());
                if (amount == 0) continue;
                ItemStack simulated = inventory.extractItem(slot, amount, true);
                if (simulated.getCount() != amount || !ItemStack.isSameItemSameComponents(simulated, template)) continue;
                after = before.getCount() == amount ? ItemStack.EMPTY : before.copyWithCount(before.getCount() - amount);
            }
            changes.add(new Change(slot, before, after));
            remaining -= amount;
        }
        if (remaining != 0) throw new IllegalStateException(insert ? "Vault full for this item" : "Insufficient exact stock");
        var applied = new ArrayList<Change>();
        try {
            for (Change change : changes) {
                if (!ItemStack.matches(inventory.getStackInSlot(change.slot), change.before))
                    throw new IllegalStateException("Vault changed during transfer");
                applied.add(change);
                inventory.setStackInSlot(change.slot, change.after.copy());
            }
            return new Receipt(inventory, List.copyOf(applied));
        } catch (RuntimeException failed) {
            new Receipt(inventory, List.copyOf(applied)).rollback();
            throw failed;
        }
    }
    private record Change(int slot, ItemStack before, ItemStack after) {}
    public static final class Receipt {
        private final IItemHandlerModifiable inventory;
        private final List<Change> changes;
        private boolean active = true;
        private Receipt(IItemHandlerModifiable inventory, List<Change> changes) {
            this.inventory = inventory; this.changes = changes;
        }
        public void complete() { active = false; }
        public void rollback() {
            if (!active) return;
            for (var change : changes)
                if (!ItemStack.matches(inventory.getStackInSlot(change.slot), change.after)
                    && !ItemStack.matches(inventory.getStackInSlot(change.slot), change.before))
                    throw new IllegalStateException("Refusing to overwrite an unrelated vault change");
            for (int i = changes.size() - 1; i >= 0; i--) {
                var change = changes.get(i);
                inventory.setStackInSlot(change.slot, change.before.copy());
            }
            active = false;
        }
    }
    private VaultItemTransfer() {}
}
