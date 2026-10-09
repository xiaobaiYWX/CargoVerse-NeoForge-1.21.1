package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.material.MapColor;

/**
 * Sparse structure-authoring marker for one independent foundation support.
 */
public final class FoundationExtensionBlock extends FoundationMarkerBlock {
    public FoundationExtensionBlock() {
        super(MapColor.COLOR_YELLOW);
    }

    @Override
    protected MapCodec<? extends FoundationExtensionBlock> codec() {
        return simpleCodec(properties -> new FoundationExtensionBlock());
    }
}
