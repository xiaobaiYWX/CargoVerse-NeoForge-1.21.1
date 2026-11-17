package cn.or15.cargoverse.playertrade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Fixed operation volume behind the authored player trade terminals; no marker blocks or saved area entry. */
public final class PlayerCargoArea {
    public static final int SIDE = 16;
    public static final int HEIGHT = 8;

    public enum Alignment {
        LEFT, CENTER, RIGHT;

        public static Alignment read(String value) {
            try { return valueOf(value); }
            catch (IllegalArgumentException invalid) { return CENTER; }
        }
    }

    public static AABB bounds(BlockPos pos, Direction facing, Alignment alignment) {
        // Viewed from model north: left edge is X=32px, right edge X=-16px.
        double minX = switch (alignment) {
            case LEFT -> 2 - SIDE;
            case CENTER -> .5 - SIDE / 2d;
            case RIGHT -> -1;
        };
        double maxX = minX + SIDE;
        // The terminal occupies model Z<=32px; the loading volume starts immediately behind it.
        double minZ = 2, maxZ = minZ + SIDE;
        return switch (facing) {
            case EAST -> new AABB(pos.getX()+1-maxZ, pos.getY(), pos.getZ()+minX,
                pos.getX()+1-minZ, pos.getY()+HEIGHT, pos.getZ()+maxX);
            case SOUTH -> new AABB(pos.getX()+1-maxX, pos.getY(), pos.getZ()+1-maxZ,
                pos.getX()+1-minX, pos.getY()+HEIGHT, pos.getZ()+1-minZ);
            case WEST -> new AABB(pos.getX()+minZ, pos.getY(), pos.getZ()+1-maxX,
                pos.getX()+maxZ, pos.getY()+HEIGHT, pos.getZ()+1-minX);
            default -> new AABB(pos.getX()+minX, pos.getY(), pos.getZ()+minZ,
                pos.getX()+maxX, pos.getY()+HEIGHT, pos.getZ()+maxZ);
        };
    }

    private PlayerCargoArea() {}
}
