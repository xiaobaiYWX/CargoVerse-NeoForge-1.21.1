package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.server.level.ServerLevel;

/** Updates only bound components from the instance layout; never replaces world blocks or rereads a template. */
public final class CargoPhysicalAppearanceService {
    private CargoPhysicalAppearanceService() {}
    public static RefreshResult refresh(ServerLevel level,CargoContainerInstance asset) {
        if(level==null || asset==null || asset.physical()==null) return RefreshResult.complete(0,0,"no_physical_structure");
        var access=CargoPhysicsAdapters.current().blockAccess(level,asset.physical());
        if(access.isEmpty()) return new RefreshResult(true,0,0,"physical_structure_unavailable");
        var blocks=access.get(); var picture=CargoDecalPresentation.of(asset); int updated=0,conflicts=0;
        for(var slot:asset.physical().layout().displays()) {
            var pos=blocks.templateOrigin().offset(slot.position());
            if(!(blocks.level().getBlockEntity(pos) instanceof CargoDecalAnchorBlockEntity anchor)
                || anchor.containerId()!=asset.containerId() || !blocks.level().getBlockState(pos).equals(slot.state())) { conflicts++; continue; }
            if(anchor.updateDisplay(asset.containerId(),picture.artwork(slot.condition(),slot.slot()))) updated++;
        }
        var slots=asset.physical().layout().displays().stream().filter(CargoPhysicalLayout.DisplaySlot::condition)
            .map(CargoPhysicalLayout.DisplaySlot::slot).collect(java.util.stream.Collectors.toSet());
        int missing=0; for(int i=0;i<picture.conditions().size();i++) if(!slots.contains(i)) missing++;
        return new RefreshResult(false,updated,conflicts,missing,"ok");
    }
    public record RefreshResult(boolean retry,int updated,int conflicts,int missingConditionSlots,String reason) {
        public RefreshResult(boolean retry,int updated,int conflicts,String reason) { this(retry,updated,conflicts,0,reason); }
        static RefreshResult complete(int updated,int conflicts,String reason) { return new RefreshResult(false,updated,conflicts,0,reason); }
    }
}
