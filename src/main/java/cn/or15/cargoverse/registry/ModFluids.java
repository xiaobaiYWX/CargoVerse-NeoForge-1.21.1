package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Void Mixture fluid registration and identity checks. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,
            CargoVerseMod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> VOID_MIXTURE_TYPE =
        FLUID_TYPES.register("void_mixture", () -> new FluidType(
            FluidType.Properties.create().density(950).viscosity(1250)
                .canConvertToSource(false)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)) {
        });

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source>
        VOID_MIXTURE = FLUIDS.register("void_mixture",
            () -> new BaseFlowingFluid.Source(properties()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing>
        FLOWING_VOID_MIXTURE = FLUIDS.register("flowing_void_mixture",
            () -> new BaseFlowingFluid.Flowing(properties()));

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(VOID_MIXTURE_TYPE,
            VOID_MIXTURE, FLOWING_VOID_MIXTURE)
            .bucket(ModItems.VOID_MIXTURE_BUCKET)
            .block(ModBlocks.VOID_MIXTURE)
            .tickRate(5)
            .slopeFindDistance(4)
            .levelDecreasePerBlock(1);
    }

    public static boolean isVoidMixture(FluidStack stack) {
        return stack != null && !stack.isEmpty()
            && (stack.getFluid() == VOID_MIXTURE.get()
                || stack.getFluid() == FLOWING_VOID_MIXTURE.get());
    }

    private ModFluids() {
    }
}
