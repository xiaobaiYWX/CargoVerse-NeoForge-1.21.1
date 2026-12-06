package cn.or15.cargoverse.mixin.sable;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.blockentity.CargoMassPlaceholderBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PhysicsBlockPropertyHelper.class, remap = false)
public abstract class PhysicsBlockPropertyHelperMixin {
    @Inject(method = "getMass", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cargoverse$readCustomMass(BlockGetter level,
                                                       BlockPos pos,
                                                       BlockState state,
                                                       CallbackInfoReturnable<Double> callback) {
        if (state.getBlock() instanceof MassTrimBlock) {
            callback.setReturnValue((double) state.getValue(MassTrimBlock.MASS));
            return;
        }
        if (!state.is(ModBlocks.CARGO_MASS_PLACEHOLDER.get())) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof CargoMassPlaceholderBlockEntity placeholder) {
            callback.setReturnValue(placeholder.getAssignedMass());
        } else {
            callback.setReturnValue(0.0D);
        }
    }
}
