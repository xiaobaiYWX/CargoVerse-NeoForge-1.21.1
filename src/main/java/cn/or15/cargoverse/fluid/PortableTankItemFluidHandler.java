package cn.or15.cargoverse.fluid;

import cn.or15.cargoverse.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/** Item capability for the single-fluid, 10-bucket portable tank. */
public final class PortableTankItemFluidHandler extends FluidHandlerItemStack {
    public PortableTankItemFluidHandler(ItemStack container) {
        super(ModDataComponents.PORTABLE_TANK_FLUID, container,
            PortableTankStorage.CAPACITY);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return PortableTankStorage.accepts(stack);
    }

    @Override
    public boolean canFillFluidType(FluidStack fluid) {
        return PortableTankStorage.accepts(fluid);
    }

    @Override
    public boolean canDrainFluidType(FluidStack fluid) {
        return PortableTankStorage.accepts(fluid);
    }
}
