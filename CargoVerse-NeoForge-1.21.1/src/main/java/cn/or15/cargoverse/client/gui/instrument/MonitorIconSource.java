package cn.or15.cargoverse.client.gui.instrument;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Display sources, independent of cargo rules. Content is rasterized once, never drawn as world geometry. */
public sealed interface MonitorIconSource {
    final class Item implements MonitorIconSource {
        private final ItemStack stack;
        public Item(ItemStack stack) { this.stack=stack.copyWithCount(1); }
        public ItemStack sample() { return stack.copy(); }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
        @Override public boolean equals(Object other) { return other instanceof Item item && ItemStack.isSameItemSameComponents(stack,item.stack); }
    }
    final class Fluid implements MonitorIconSource {
        private final FluidStack stack;
        public Fluid(FluidStack stack) { this.stack=stack.copyWithAmount(1000); }
        public FluidStack sample() { return stack.copy(); }
        @Override public int hashCode() { return FluidStack.hashFluidAndComponents(stack); }
        @Override public boolean equals(Object other) { return other instanceof Fluid fluid && FluidStack.isSameFluidSameComponents(stack,fluid.stack); }
    }
    /** Static default entity preview; it neither ticks nor spawns a live entity in the world. */
    record Entity(ResourceLocation type) implements MonitorIconSource { public Entity { java.util.Objects.requireNonNull(type); } }
}
