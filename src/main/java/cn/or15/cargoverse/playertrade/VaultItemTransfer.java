package cn.or15.cargoverse.playertrade;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Server-thread journal for native item capabilities; never a persistent inventory copy. */
public final class VaultItemTransfer {
    public static int insertable(IItemHandler handler, ItemStack sample, int count) {
        int remaining = count;
        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            if (!handler.isItemValid(slot, sample)) continue;
            int proposed = Math.min(remaining, Math.min(sample.getMaxStackSize(), handler.getSlotLimit(slot)));
            if (proposed > 0) remaining -= proposed - handler.insertItem(slot, sample.copyWithCount(proposed), true).getCount();
        }
        return count - remaining;
    }

    public static Receipt execute(IItemHandler inventory, ItemStack template, int count, boolean insert) {
        if (count <= 0 || template.isEmpty()) throw new IllegalArgumentException("Invalid transfer");
        var applied=new ArrayList<Change>();int remaining=count;
        try {
            for(int slot=0;slot<inventory.getSlots()&&remaining>0;slot++)while(remaining>0){
                var before=inventory.getStackInSlot(slot).copy();
                if(!before.isEmpty()&&!ItemStack.isSameItemSameComponents(before,template))break;
                int requested=Math.min(remaining,template.getMaxStackSize());int moved;
                if(insert){if(!inventory.isItemValid(slot,template))break;var rest=inventory.insertItem(slot,template.copyWithCount(requested),true);moved=requested-rest.getCount();}
                else {var simulated=inventory.extractItem(slot,requested,true);if(!simulated.isEmpty()&&!ItemStack.isSameItemSameComponents(simulated,template))throw new IllegalStateException("Capability returned another item");moved=simulated.getCount();}
                if(moved<0||moved>requested)throw new IllegalStateException("Invalid item capability simulation");if(moved==0)break;
                try{if(insert)inventory.insertItem(slot,template.copyWithCount(moved),false);else inventory.extractItem(slot,moved,false);}
                finally{var actual=inventory.getStackInSlot(slot).copy();if(!ItemStack.matches(actual,before)){
                    if(!applied.isEmpty()&&applied.getLast().slot==slot){var first=applied.getLast().before;applied.set(applied.size()-1,new Change(slot,first,actual));}
                    else applied.add(new Change(slot,before,actual));
                }}
                int expected=Math.addExact(before.getCount(),insert?moved:-moved);var after=expected==0?ItemStack.EMPTY:template.copyWithCount(expected);
                if(!ItemStack.matches(inventory.getStackInSlot(slot),after))throw new IllegalStateException("Storage capability transfer mismatch");remaining-=moved;
            }
            if(remaining!=0)throw new IllegalStateException(insert?"Storage full for this item":"Insufficient exact stock");
            return new Receipt(inventory, List.copyOf(applied), insert);
        }catch(RuntimeException failure){try{new Receipt(inventory,List.copyOf(applied),insert).rollback();}catch(RuntimeException compensation){failure.addSuppressed(compensation);}throw failure;}
    }
    private record Change(int slot, ItemStack before, ItemStack after) {}
    public static final class Receipt {
        private final IItemHandler inventory;
        private final List<Change> changes;
        private final boolean insert;
        private boolean active = true;
        private Receipt(IItemHandler inventory, List<Change> changes, boolean insert) {
            this.inventory = inventory; this.changes = changes;
            this.insert = insert;
        }
        public void complete() {
            if (!active) return;
            active = false;
            if (inventory instanceof TunnelItemStorage tunnel) {
                try {
                    tunnel.animate(changes.stream().mapToInt(Change::slot), insert);
                } catch (RuntimeException failure) {
                    cn.or15.cargoverse.CargoVerseMod.LOGGER.debug("Could not play tunnel delivery animation", failure);
                }
            }
        }
        public void rollback() {
            if (!active) return;
            for (var change : changes)
                if (!ItemStack.matches(inventory.getStackInSlot(change.slot), change.after)
                    && !ItemStack.matches(inventory.getStackInSlot(change.slot), change.before))
                    throw new IllegalStateException("Refusing to overwrite an unrelated vault change");
            for (int i = changes.size() - 1; i >= 0; i--) {
                var change = changes.get(i);
                TunnelItemStorage.restore(inventory,change.slot,change.before);
            }
            active = false;
        }
    }
    private VaultItemTransfer() {}
}
