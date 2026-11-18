package cn.or15.cargoverse.playertrade;
import java.util.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;
/** Bounded view of capability slots, preserving each provider's insertion/extraction rules. */
final class TunnelItemStorage implements IItemHandler {
    private final List<IItemHandler> handlers;
    private final int slots;
    TunnelItemStorage(List<IItemHandler> handlers){this.handlers=List.copyOf(handlers);this.slots=handlers.stream().mapToInt(IItemHandler::getSlots).sum();}
    private record Slot(IItemHandler handler,int index){}
    private Slot slot(int index){for(var handler:handlers){if(index<handler.getSlots()&&index>=0)return new Slot(handler,index);index-=handler.getSlots();}throw new IndexOutOfBoundsException();}
    @Override public int getSlots(){return slots;}
    @Override public ItemStack getStackInSlot(int index){var s=slot(index);return s.handler.getStackInSlot(s.index);}
    @Override public ItemStack insertItem(int index,ItemStack stack,boolean simulate){var s=slot(index);return s.handler.insertItem(s.index,stack,simulate);}
    @Override public ItemStack extractItem(int index,int count,boolean simulate){var s=slot(index);return s.handler.extractItem(s.index,count,simulate);}
    @Override public int getSlotLimit(int index){var s=slot(index);return s.handler.getSlotLimit(s.index);}
    @Override public boolean isItemValid(int index,ItemStack stack){var s=slot(index);return s.handler.isItemValid(s.index,stack);}
    static void restore(IItemHandler handler,int index,ItemStack before){
        if(handler instanceof TunnelItemStorage combined){var s=combined.slot(index);restore(s.handler,s.index,before);return;}
        if(handler instanceof IItemHandlerModifiable writable){writable.setStackInSlot(index,before.copy());return;}
        while(!ItemStack.matches(handler.getStackInSlot(index),before)) {
            var current=handler.getStackInSlot(index).copy();int difference=current.getCount()-before.getCount();
            if(difference>0)handler.extractItem(index,Math.min(difference,current.getMaxStackSize()),false);
            else if(difference<0)handler.insertItem(index,before.copyWithCount(Math.min(-difference,before.getMaxStackSize())),false);
            if(ItemStack.matches(handler.getStackInSlot(index),current))throw new IllegalStateException("Storage capability refused transfer compensation");
        }
    }
}
