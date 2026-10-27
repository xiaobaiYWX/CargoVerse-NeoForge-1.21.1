package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** No coordinate guessing: a moved component must still occupy its recorded slot in the original assembly. */
public final class CargoPhysicalComponents {
    private CargoPhysicalComponents() {}
    public static boolean belongsTo(ServerLevel level,BlockEntity component,long id,boolean mass) {
        var asset=CargoContainerSavedData.get(level).get(id);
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
