package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;

/** Player sales terminal uses the shared authored model geometry with its own actions. */
public final class PlayerContainerLoaderSurfaces {
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount) {
        return ContainerLoaderSurfaces.create(pos, facing, amount, true);
    }
    private PlayerContainerLoaderSurfaces() {}
}
