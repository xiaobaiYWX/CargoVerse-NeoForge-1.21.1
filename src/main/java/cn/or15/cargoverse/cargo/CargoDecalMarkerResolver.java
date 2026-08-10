package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class CargoDecalMarkerResolver {
    private CargoDecalMarkerResolver() {}

    public static BlockState resolve(BlockState templateState, String cargoType, List<String> affixIds) {
        if (templateState == null) return Blocks.AIR.defaultBlockState();
        if (templateState.is(ModBlocks.CARGO_TYPE_DECAL_MARKER.get())) {
            String type = CargoType.normalize(cargoType);
            return copyAppearance(templateState, ModBlocks.DECALS.getOrDefault(type, ModBlocks.DECALS.get(CargoType.NONE.id())).get().defaultBlockState());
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
