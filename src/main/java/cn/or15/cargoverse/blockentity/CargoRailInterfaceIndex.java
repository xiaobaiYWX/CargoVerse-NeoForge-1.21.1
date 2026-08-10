package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAnchorLocal;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectGlobal;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;

/** Owns the broad-phase world-space index used by rail endpoint capture. */
final class CargoRailInterfaceIndex {
    private final Map<SpatialCell, Map<BlockPos, InterfaceCandidate>> candidatesByCell = new HashMap<>();
    private final Map<BlockPos, SpatialCell> cellByInterface = new HashMap<>();

    void update(ServerLevel level, CargoRailBlockEntity interfaceEntity) {
        BlockPos pos = interfaceEntity.getBlockPos().immutable();
        if (!(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
            || cargo.getUniqueId() == null || !isInterface(interfaceEntity)) {
            remove(pos);
            return;
        }
        Vector3d global = projectGlobal(level, interfaceAnchorLocal(interfaceEntity));
        SpatialCell nextCell = SpatialCell.of(global);
        SpatialCell previousCell = this.cellByInterface.put(pos, nextCell);
        if (previousCell != null && !previousCell.equals(nextCell)) removeFromCell(previousCell, pos);
        this.candidatesByCell.computeIfAbsent(nextCell, ignored -> new HashMap<>())
            .put(pos, new InterfaceCandidate(interfaceEntity, cargo, cargo.getUniqueId(), global));
    }

    void remove(BlockPos interfacePos) {
        SpatialCell cell = this.cellByInterface.remove(interfacePos);
        if (cell != null) removeFromCell(cell, interfacePos);
    }

    List<InterfaceCandidate> nearby(Vector3d globalPosition, int radiusInCells) {
        SpatialCell center = SpatialCell.of(globalPosition);
        List<InterfaceCandidate> result = new ArrayList<>();
        for (int x = -radiusInCells; x <= radiusInCells; x++) {
            for (int y = -radiusInCells; y <= radiusInCells; y++) {
                for (int z = -radiusInCells; z <= radiusInCells; z++) {
                    result.addAll(this.candidatesByCell.getOrDefault(center.offset(x, y, z), Map.of()).values());
                }
            }
        }
        return result;
    }

    private void removeFromCell(SpatialCell cell, BlockPos interfacePos) {
        Map<BlockPos, InterfaceCandidate> indexed = this.candidatesByCell.get(cell);
        if (indexed == null) return;
        indexed.remove(interfacePos);
        if (indexed.isEmpty()) this.candidatesByCell.remove(cell);
    }
}
