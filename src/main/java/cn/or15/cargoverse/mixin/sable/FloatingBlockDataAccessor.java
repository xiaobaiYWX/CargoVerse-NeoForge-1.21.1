package cn.or15.cargoverse.mixin.sable;

import dev.ryanhcode.sable.physics.floating_block.FloatingBlockData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Material amount is independent of the carrying body's mass and self-lift limiting. */
@Mixin(value = FloatingBlockData.class, remap = false)
public interface FloatingBlockDataAccessor {
    @Accessor("totalScale")
    double cargoverse$getMaterialAmount();
}
