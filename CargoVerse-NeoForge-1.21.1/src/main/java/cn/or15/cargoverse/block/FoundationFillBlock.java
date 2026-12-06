package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.material.MapColor;

/** Exact footprint mask for terrain-backed, large-area foundation filling. */
public final class FoundationFillBlock extends FoundationMarkerBlock {
    public FoundationFillBlock() {
        super(MapColor.COLOR_LIGHT_BLUE);
    }

    @Override
    protected MapCodec<? extends FoundationFillBlock> codec() {
        return simpleCodec(properties -> new FoundationFillBlock());
    }
}
