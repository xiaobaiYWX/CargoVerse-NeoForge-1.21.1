package cn.or15.cargoverse.worldui;

import net.minecraft.core.Direction;

/** Stable screen-plane axes for the six-way instrument test surfaces. */
public final class WorldUiSurfaceOrientation {
    private WorldUiSurfaceOrientation() {
    }

    /** Physical direction corresponding to the right-hand side of the displayed surface. */
    public static Direction right(Direction front) {
        return switch (front) {
            case NORTH -> Direction.WEST;
            case SOUTH -> Direction.EAST;
            case EAST -> Direction.NORTH;
            case WEST -> Direction.SOUTH;
            case UP -> Direction.EAST;
            case DOWN -> Direction.WEST;
        };
    }

    /** Physical direction corresponding to the bottom of the displayed surface. */
    public static Direction down(Direction front) {
        return front.getAxis().isVertical() ? Direction.SOUTH : Direction.DOWN;
    }
}
