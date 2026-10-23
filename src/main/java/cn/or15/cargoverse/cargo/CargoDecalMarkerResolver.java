package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class CargoDecalMarkerResolver {
    public static final net.minecraft.resources.ResourceLocation NONE_DECAL =
        net.minecraft.resources.ResourceLocation.parse("cargoverse:decal_none");
    private CargoDecalMarkerResolver() {}

    public static BlockState resolve(BlockState templateState,net.minecraft.resources.ResourceLocation decalId,List<String> affixIds) {
        if (templateState == null) return Blocks.AIR.defaultBlockState();
        if (templateState.is(ModBlocks.CARGO_CLASS_DECAL_MARKER.get())) {
            var registry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            var decal = decalId != null && registry.containsKey(decalId) ? registry.get(decalId) : null;
            if (!isDisplayDecal(decal)) decal = ModBlocks.DECALS.get("none").get();
            return copyAppearance(templateState, decal.defaultBlockState());
        }
        if (templateState.is(ModBlocks.AFFIX_DECAL_MARKER.get())) {
            int slot = templateState.getValue(AffixDecalMarkerBlock.SLOT);
            if (affixIds == null || slot < 0 || slot >= CargoAffixHelper.MAX_AFFIXES || slot >= affixIds.size()) return Blocks.AIR.defaultBlockState();
            String affixId = normalizeAffixId(affixIds.get(slot));
            var decal = ModBlocks.DECALS.get("warning_" + affixId);
            return decal == null ? Blocks.AIR.defaultBlockState() : copyAppearance(templateState, decal.get().defaultBlockState());
        }
        return templateState;
    }

    /** Template markers are not final artwork, even though they share decal placement properties. */
    public static boolean isDisplayDecal(Block block) {
        return block instanceof StaticDecalBlock
            && !(block instanceof cn.or15.cargoverse.block.CargoClassDecalMarkerBlock)
            && !(block instanceof AffixDecalMarkerBlock);
    }

    private static BlockState copyAppearance(BlockState source, BlockState target) {
        return target
            .setValue(StaticDecalBlock.FACING, source.getValue(StaticDecalBlock.FACING))
            .setValue(StaticDecalBlock.SIZE, source.getValue(StaticDecalBlock.SIZE));
    }

    private static String normalizeAffixId(String raw) {
        String value = raw == null ? "" : raw.trim();
        int separator = value.indexOf(':');
        return separator >= 0 ? value.substring(separator + 1) : value;
    }
}
