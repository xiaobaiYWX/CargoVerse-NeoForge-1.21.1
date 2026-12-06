package cn.or15.cargoverse.mixin.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the immutable vanilla climate record without deriving rainfall from colors. */
@Mixin(Biome.class)
public interface BiomeClimateAccessor {
    @Accessor("climateSettings")
    Biome.ClimateSettings cargoverse$getClimateSettings();

    @Invoker("getTemperature")
    float cargoverse$invokeGetTemperature(BlockPos pos);
}
