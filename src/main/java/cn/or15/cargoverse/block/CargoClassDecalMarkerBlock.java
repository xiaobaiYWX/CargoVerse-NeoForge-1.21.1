package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;

public final class CargoClassDecalMarkerBlock extends CargoDecalAnchorBlock {
    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new CargoClassDecalMarkerBlock());
    }
}
