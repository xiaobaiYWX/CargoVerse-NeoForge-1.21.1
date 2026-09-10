package cn.or15.cargoverse.fluid;

import cn.or15.cargoverse.registry.ModFluids;
import net.neoforged.neoforge.fluids.FluidStack;

/** Shared storage rules for placed and carried portable tanks. */
public final class PortableTankStorage {
    public static final int CAPACITY = 10_000;

    public static boolean accepts(FluidStack fluid) {
        return ModFluids.isVoidMixture(fluid);
    }

    public static FluidStack normalizedCopy(FluidStack fluid) {
        if (!accepts(fluid)) return FluidStack.EMPTY;
        return fluid.copyWithAmount(Math.min(fluid.getAmount(), CAPACITY));
    }

    private PortableTankStorage() {
    }
}
