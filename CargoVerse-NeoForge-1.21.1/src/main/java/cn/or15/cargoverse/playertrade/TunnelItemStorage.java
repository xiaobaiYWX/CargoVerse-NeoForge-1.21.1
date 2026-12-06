package cn.or15.cargoverse.playertrade;
import java.util.*;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;
/** Bounded view of capability slots, preserving each provider's insertion/extraction rules. */
final class TunnelItemStorage implements IItemHandler {
    record Provider(IItemHandler handler, BlockPos entrance) {}

    private final List<Provider> providers;
    private final int slots;
    private final ServerLevel level;
    private final BlockPos terminal;

    TunnelItemStorage(List<IItemHandler> handlers) {
        this(handlers.stream().map(handler -> new Provider(handler, null)).toList(), null, null);
    }

    TunnelItemStorage(List<Provider> providers, ServerLevel level, BlockPos terminal) {
        this.providers = List.copyOf(providers);
        this.slots = providers.stream().mapToInt(provider -> provider.handler().getSlots()).sum();
        this.level = level;
        this.terminal = terminal;
    }

    private record Slot(Provider provider, int index) {
        IItemHandler handler() { return provider.handler(); }
    }

    private Slot slot(int index) {
        for (var provider : providers) {
            int count = provider.handler().getSlots();
            if (index < count && index >= 0) return new Slot(provider, index);
            index -= count;
        }
        throw new IndexOutOfBoundsException();
    }

    void animate(IntStream changedSlots, boolean insert) {
        if (level == null || level.players().isEmpty()) return;
        var network = PlayerTradeLogisticsNetwork.get(level);
        changedSlots.mapToObj(index -> slot(index).provider().entrance()).distinct()
            .forEach(entrance -> network.animateDelivery(level, terminal, entrance, insert));
    }

    @Override public int getSlots() { return slots; }
    @Override public ItemStack getStackInSlot(int index) { var s = slot(index); return s.handler().getStackInSlot(s.index); }
    @Override public ItemStack insertItem(int index, ItemStack stack, boolean simulate) { var s = slot(index); return s.handler().insertItem(s.index, stack, simulate); }
    @Override public ItemStack extractItem(int index, int count, boolean simulate) { var s = slot(index); return s.handler().extractItem(s.index, count, simulate); }
    @Override public int getSlotLimit(int index) { var s = slot(index); return s.handler().getSlotLimit(s.index); }
    @Override public boolean isItemValid(int index, ItemStack stack) { var s = slot(index); return s.handler().isItemValid(s.index, stack); }
    static void restore(IItemHandler handler,int index,ItemStack before){
        if(handler instanceof TunnelItemStorage combined){var s=combined.slot(index);restore(s.handler(),s.index,before);return;}
        if(handler instanceof IItemHandlerModifiable writable){writable.setStackInSlot(index,before.copy());return;}
        while(!ItemStack.matches(handler.getStackInSlot(index),before)) {
            var current=handler.getStackInSlot(index).copy();int difference=current.getCount()-before.getCount();
            if(difference>0)handler.extractItem(index,Math.min(difference,current.getMaxStackSize()),false);
            else if(difference<0)handler.insertItem(index,before.copyWithCount(Math.min(-difference,before.getMaxStackSize())),false);
            if(ItemStack.matches(handler.getStackInSlot(index),current))throw new IllegalStateException("Storage capability refused transfer compensation");
        }
    }
}
