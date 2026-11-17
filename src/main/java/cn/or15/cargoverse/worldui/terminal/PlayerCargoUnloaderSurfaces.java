package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;

/** Shared acquisition model geometry with player trade actions. */
public final class PlayerCargoUnloaderSurfaces {
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount) {
        return CargoUnloaderSurfaces.create(pos,facing,amount,true);
    }
    private PlayerCargoUnloaderSurfaces() {}
}
