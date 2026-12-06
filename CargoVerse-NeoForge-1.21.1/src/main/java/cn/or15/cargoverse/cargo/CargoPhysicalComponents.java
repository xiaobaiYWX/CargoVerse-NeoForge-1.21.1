package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** No coordinate guessing: a moved component must still occupy its recorded slot in the original assembly. */
public final class CargoPhysicalComponents {
    private CargoPhysicalComponents() {}

    /** Called only by first-generation assembly; refreshes must never convert or adopt ordinary world blocks. */
    public static void createRuntimeDisplays(ServerLevel level, BlockPos origin, List<BlockPos> positions) {
        for (var pos : positions) {
            var state = level.getBlockState(pos);
            boolean condition = state.is(ModBlocks.AFFIX_DECAL_MARKER.get());
            if (!condition && !state.is(ModBlocks.CARGO_CLASS_DECAL_MARKER.get())) continue;
            var slot = new CargoPhysicalLayout.DisplaySlot(pos.subtract(origin), condition,
                state.getValue(StaticDecalBlock.FACING), state.getValue(StaticDecalBlock.SIZE),
                condition ? state.getValue(AffixDecalMarkerBlock.SLOT) : 0);
            level.setBlock(pos, slot.state(), Block.UPDATE_ALL);
        }
    }

    public static boolean belongsTo(ServerLevel level,BlockEntity component,long id,boolean mass) {
        var asset=CargoInstanceRepository.get(level).peekById(id);
        if(asset==null || asset.physical()==null) return false;
        if(!asset.physical().dimensionId().isBlank() && !asset.physical().dimensionId().equals(level.dimension().location().toString())) return false;
        var physics=CargoPhysicsAdapters.current();
        if(!physics.isContainerLoaded(level,asset.physical())) return false;
        var access=physics.blockAccess(level,asset.physical());
        if(access.isEmpty()) return false;
        var positions=mass?asset.physical().layout().massAnchors():asset.physical().layout().displays().stream()
            .map(CargoPhysicalLayout.DisplaySlot::position).toList();
        for(var pos:positions) if(access.get().level().getBlockEntity(access.get().templateOrigin().offset(pos))==component) return true;
        return false;
    }
}
