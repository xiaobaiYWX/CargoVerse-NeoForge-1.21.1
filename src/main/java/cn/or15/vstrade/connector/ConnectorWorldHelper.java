package cn.or15.vstrade.connector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.VectorConversionsMCKt;

public final class ConnectorWorldHelper {
    private ConnectorWorldHelper() {
    }

    public static Vector3d getWorldCenter(Level level, BlockPos pos) {
        Vector3d out = new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        if (level == null || pos == null) {
            return out;
        }
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, pos);
        if (ship == null) {
            return out;
        }
        Vec3 world = VSGameUtilsKt.toWorldCoordinates(ship, Vec3.atCenterOf(pos));
        return VectorConversionsMCKt.toJOML(world);
    }

    public static Vector3d getWorldFaceCenter(Level level, BlockPos pos, Direction facing) {
        Vector3d out = getFaceCenter(pos, facing);
        if (level == null || pos == null) {
            return out;
        }
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, pos);
        if (ship == null) {
            return out;
        }
        Vec3 world = VSGameUtilsKt.toWorldCoordinates(
            ship,
            new Vec3(out.x, out.y, out.z)
        );
        return VectorConversionsMCKt.toJOML(world);
    }

    public static Vector3d getShipFaceCenter(BlockPos pos, Direction facing) {
        return getFaceCenter(pos, facing);
    }

    private static Vector3d getFaceCenter(BlockPos pos, Direction facing) {
        return new Vector3d(
            pos.getX() + 0.5D + facing.getStepX() * 0.5D,
            pos.getY() + 0.5D + facing.getStepY() * 0.5D,
            pos.getZ() + 0.5D + facing.getStepZ() * 0.5D
        );
    }
}
