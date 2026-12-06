package cn.or15.cargoverse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.phys.Vec3;

public final class IndustrialLiquidBlock extends LiquidBlock {
    public enum ContactEffect { NONE, RESIN, COOLANT, NUTRIENT, SEALANT }

    private static final Vec3 POWDER_SNOW_MOTION = new Vec3(0.9F, 1.5, 0.9F);
    private static final int REFRESH_WINDOW = 5;
    private final ContactEffect contact;

    public IndustrialLiquidBlock(FlowingFluid fluid, Properties properties, ContactEffect contact) {
        super(fluid, properties);
        this.contact = contact;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (contact == ContactEffect.NONE || !(entity instanceof Player player) || player.isSpectator()
            || player.getBoundingBox().minY >= pos.getY() + state.getFluidState().getHeight(level, pos)) return;

        if (contact == ContactEffect.COOLANT) {
            player.makeStuckInBlock(state, POWDER_SNOW_MOTION);
            player.setIsInPowderSnow(true);
            return;
        }
        if (level.isClientSide) return;

        switch (contact) {
            case RESIN -> {
                applyContactEffect(player, MobEffects.POISON, 80, 0);
                applyContactEffect(player, MobEffects.CONFUSION, 100, 0);
            }
            case NUTRIENT -> applyContactEffect(player, MobEffects.REGENERATION, 55, 0);
            case SEALANT -> applyContactEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 25, 2);
            default -> { }
        }
    }

    private static void applyContactEffect(Player player, Holder<MobEffect> effect, int duration, int amplifier) {
        var active = player.getEffect(effect);
        // Let periodic effects count down long enough to tick. Preserve stronger effects from other sources.
        if (active == null || active.getAmplifier() < amplifier || (active.getAmplifier() == amplifier
            && !active.isInfiniteDuration() && active.getDuration() <= REFRESH_WINDOW)) {
            player.addEffect(new MobEffectInstance(effect, duration, amplifier));
        }
    }
}
