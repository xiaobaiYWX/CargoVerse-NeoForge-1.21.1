package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.*;

/** Test gas uses the standard FluidStack API; no placeable world fluid or independent gas inventory. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,CargoVerseMod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS=DeferredRegister.create(Registries.FLUID,CargoVerseMod.MOD_ID);
    public static final DeferredHolder<FluidType,FluidType> MAGMA_GAS_TYPE=TYPES.register("magma_gas",()->new FluidType(
        FluidType.Properties.create().descriptionId("fluid_type.cargoverse.magma_gas").density(1).viscosity(100)
            .canSwim(false).canDrown(false).canHydrate(false).canExtinguish(false).lightLevel(8)));
    public static final DeferredHolder<Fluid,BaseFlowingFluid.Source> MAGMA_GAS=FLUIDS.register("magma_gas",()->new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<Fluid,BaseFlowingFluid.Flowing> FLOWING_MAGMA_GAS=FLUIDS.register("flowing_magma_gas",()->new BaseFlowingFluid.Flowing(properties()));
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(MAGMA_GAS_TYPE,MAGMA_GAS,FLOWING_MAGMA_GAS).bucket(()->ModItems.MAGMA_GAS_BUCKET.get());
    }
    private ModFluids() {}
}
