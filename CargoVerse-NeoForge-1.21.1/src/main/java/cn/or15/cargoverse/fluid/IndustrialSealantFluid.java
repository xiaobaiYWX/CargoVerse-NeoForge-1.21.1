package cn.or15.cargoverse.fluid;

import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import net.neoforged.neoforge.fluids.FluidType;

/** Reuses lava's spread and resistance with an independent fluid identity. */
public abstract class IndustrialSealantFluid extends LavaFluid {
    @Override public Fluid getFlowing() { return ModFluids.FLOWING_INDUSTRIAL_SEALANT.get(); }
    @Override public Fluid getSource() { return ModFluids.INDUSTRIAL_SEALANT.get(); }
    @Override public FluidType getFluidType() { return ModFluids.INDUSTRIAL_SEALANT_TYPE.get(); }
    @Override public Item getBucket() { return ModItems.INDUSTRIAL_SEALANT_BUCKET.get(); }
    @Override public boolean isSame(Fluid fluid) { return fluid == getSource() || fluid == getFlowing(); }

    @Override
    public BlockState createLegacyBlock(FluidState state) {
        return ModBlocks.INDUSTRIAL_SEALANT.get().defaultBlockState()
            .setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    @Override public ParticleOptions getDripParticle() { return null; }
    @Override protected boolean isRandomlyTicking() { return false; }
    @Override public void randomTick(Level level, BlockPos pos, FluidState state, RandomSource random) {}
    @Override public void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {}

    public static final class Source extends IndustrialSealantFluid {
        @Override public int getAmount(FluidState state) { return 8; }
        @Override public boolean isSource(FluidState state) { return true; }
    }

    public static final class Flowing extends IndustrialSealantFluid {
        public Flowing() {
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override public int getAmount(FluidState state) { return state.getValue(LEVEL); }
        @Override public boolean isSource(FluidState state) { return false; }
    }
}
