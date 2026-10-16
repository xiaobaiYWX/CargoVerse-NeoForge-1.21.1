package cn.or15.cargoverse.mixin.sable;

import dev.ryanhcode.sable.physics.floating_block.FloatingBlockController;
import dev.ryanhcode.sable.physics.floating_block.FloatingClusterContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only access to the already maintained material clusters; never ticks the physics controller. */
@Mixin(value = FloatingBlockController.class, remap = false)
public interface FloatingBlockControllerAccessor {
    @Accessor("sublevelContainer")
    FloatingClusterContainer cargoverse$getFloatingMaterials();
}
