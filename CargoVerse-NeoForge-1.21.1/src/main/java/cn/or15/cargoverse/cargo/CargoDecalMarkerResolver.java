package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import net.minecraft.world.level.block.Block;

/** Validation shared by authored artwork and dynamic display components. */
public final class CargoDecalMarkerResolver {
    public static final net.minecraft.resources.ResourceLocation NONE_DECAL =
        net.minecraft.resources.ResourceLocation.parse("cargoverse:decal_none");
    private CargoDecalMarkerResolver() {}

    /** Editor markers and runtime anchors are display slots, never selectable artwork. */
    public static boolean isDisplayDecal(Block block) {
        return block instanceof StaticDecalBlock
            && !(block instanceof cn.or15.cargoverse.block.CargoDecalAnchorBlock)
            && !(block instanceof cn.or15.cargoverse.block.CargoClassDecalMarkerBlock)
            && !(block instanceof AffixDecalMarkerBlock);
    }

}
