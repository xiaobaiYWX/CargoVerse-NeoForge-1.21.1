package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoOperationArea;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A terminal's own ground-level operation area; rods never own or route cargo. */
public interface PlayerTradeAreaController extends CargoOperationArea, PlayerTradePointBoundComponent {
    Level getLevel();
    BlockPos getBlockPos();
    BlockState getBlockState();
    boolean isRemoved();
    boolean isWorldUiStructureValid();
    BlockPos markerGroundPosition();
    PlayerTradeAreaType areaType();
    UUID areaId();
    BlockPos[] areaCorners();
    boolean isAreaFormed();
    void formArea(UUID id, BlockPos[] corners);
    void clearArea(UUID expected);

    default boolean isAreaUsable() { return PlayerTradeAreaFormationService.usable(this); }
    default void dissolveArea() {
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel server && areaId() != null) {
            var id = areaId();
            PlayerTradeAreaFormationService.dissolve(server, id);
            if (areaId() != null) clearArea(id);
        }
    }
}
