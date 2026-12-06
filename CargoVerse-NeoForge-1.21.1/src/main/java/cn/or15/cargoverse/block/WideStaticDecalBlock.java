package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;

public final class WideStaticDecalBlock extends StaticDecalBlock {
    public WideStaticDecalBlock() { super(DecalSize.WIDE_ONE); }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new WideStaticDecalBlock());
    }

    @Override
    protected DecalSize nextSize(DecalSize current) {
        return switch (current) {
            case WIDE_ONE -> DecalSize.WIDE_TWO;
            case WIDE_TWO -> DecalSize.WIDE_THREE;
            default -> DecalSize.WIDE_ONE;
        };
    }
}
