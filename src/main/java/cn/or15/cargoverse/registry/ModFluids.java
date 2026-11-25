package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.IndustrialLiquidBlock;
import cn.or15.cargoverse.block.IndustrialLiquidBlock.ContactEffect;
import cn.or15.cargoverse.fluid.IndustrialSealantFluid;
import cn.or15.cargoverse.fluid.IndustrialSealantFluidType;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, CargoVerseMod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> INDUSTRIAL_SEALANT_TYPE =
        FLUID_TYPES.register("industrial_sealant", IndustrialSealantFluidType::new);
    public static final DeferredHolder<Fluid, IndustrialSealantFluid.Source> INDUSTRIAL_SEALANT =
        FLUIDS.register("industrial_sealant", IndustrialSealantFluid.Source::new);
    public static final DeferredHolder<Fluid, IndustrialSealantFluid.Flowing> FLOWING_INDUSTRIAL_SEALANT =
        FLUIDS.register("flowing_industrial_sealant", IndustrialSealantFluid.Flowing::new);

    public static final List<ProcessLiquid> PROCESS_LIQUIDS = List.of(
        new ProcessLiquid("resin_liquid", MapColor.COLOR_LIGHT_BLUE, 1200, 2500, 20, ContactEffect.RESIN),
        new ProcessLiquid("coolant", MapColor.COLOR_CYAN, 1050, 1000, 5, ContactEffect.COOLANT),
        new ProcessLiquid("hydraulic_oil", MapColor.COLOR_YELLOW, 850, 1800, 10, ContactEffect.NONE),
        new ProcessLiquid("nutrient_solution", MapColor.COLOR_GREEN, 1000, 1000, 5, ContactEffect.NUTRIENT)
    );

    public static final class ProcessLiquid {
        private final String id;
        private final DeferredHolder<FluidType, FluidType> type;
        private final DeferredHolder<Fluid, BaseFlowingFluid.Source> source;
        private final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing;
        private final DeferredHolder<Block, LiquidBlock> block;
        private final DeferredHolder<Item, BucketItem> bucket;

        private ProcessLiquid(String id, MapColor color, int density, int viscosity, int tickRate, ContactEffect contact) {
            this.id = id;
            type = FLUID_TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("block.cargoverse." + id)
                .density(density)
                .viscosity(viscosity)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
            source = FLUIDS.register(id, () -> new BaseFlowingFluid.Source(properties(tickRate)));
            flowing = FLUIDS.register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(properties(tickRate)));
            block = ModBlocks.BLOCKS.register(id, () -> new IndustrialLiquidBlock(source.get(),
                BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).mapColor(color), contact));
            bucket = ModItems.ITEMS.register(id + "_bucket", () -> new BucketItem(source.get(),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        }

        private BaseFlowingFluid.Properties properties(int tickRate) {
            return new BaseFlowingFluid.Properties(type, source, flowing)
                .block(block).bucket(bucket).tickRate(tickRate);
        }

        public String id() { return id; }
        public FluidType type() { return type.get(); }
        public BaseFlowingFluid.Source source() { return source.get(); }
        public BaseFlowingFluid.Flowing flowing() { return flowing.get(); }
        public BucketItem bucket() { return bucket.get(); }
    }

    private ModFluids() {}
}
