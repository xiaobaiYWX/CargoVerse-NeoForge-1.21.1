package cn.or15.cargoverse.playertrade;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/** 17 planar layouts, 4 ramps and 64 branched endpoints: 170 states including ACTIVE. */
public enum PlayerTradeTunnelShape implements StringRepresentable {
    ISOLATED_Z(0), ISOLATED_X(0), NORTH(1), EAST(2), SOUTH(4), WEST(8),
    NORTH_EAST(3), NORTH_SOUTH(5), EAST_SOUTH(6), NORTH_EAST_SOUTH(7),
    NORTH_WEST(9), EAST_WEST(10), NORTH_EAST_WEST(11), SOUTH_WEST(12), NORTH_SOUTH_WEST(13), EAST_SOUTH_WEST(14), CROSS(15),
    RISING_NORTH(Kind.RAMP, Direction.NORTH, 0), RISING_EAST(Kind.RAMP, Direction.EAST, 0),
    RISING_SOUTH(Kind.RAMP, Direction.SOUTH, 0), RISING_WEST(Kind.RAMP, Direction.WEST, 0),
    LOWER_NORTH_0(Kind.LOWER, Direction.NORTH, 0),
    LOWER_NORTH_2(Kind.LOWER, Direction.NORTH, 2),
    LOWER_NORTH_4(Kind.LOWER, Direction.NORTH, 4),
    LOWER_NORTH_6(Kind.LOWER, Direction.NORTH, 6),
    LOWER_NORTH_8(Kind.LOWER, Direction.NORTH, 8),
    LOWER_NORTH_10(Kind.LOWER, Direction.NORTH, 10),
    LOWER_NORTH_12(Kind.LOWER, Direction.NORTH, 12),
    LOWER_NORTH_14(Kind.LOWER, Direction.NORTH, 14),
    LOWER_EAST_0(Kind.LOWER, Direction.EAST, 0),
    LOWER_EAST_1(Kind.LOWER, Direction.EAST, 1),
    LOWER_EAST_4(Kind.LOWER, Direction.EAST, 4),
    LOWER_EAST_5(Kind.LOWER, Direction.EAST, 5),
    LOWER_EAST_8(Kind.LOWER, Direction.EAST, 8),
    LOWER_EAST_9(Kind.LOWER, Direction.EAST, 9),
    LOWER_EAST_12(Kind.LOWER, Direction.EAST, 12),
    LOWER_EAST_13(Kind.LOWER, Direction.EAST, 13),
    LOWER_SOUTH_0(Kind.LOWER, Direction.SOUTH, 0),
    LOWER_SOUTH_1(Kind.LOWER, Direction.SOUTH, 1),
    LOWER_SOUTH_2(Kind.LOWER, Direction.SOUTH, 2),
    LOWER_SOUTH_3(Kind.LOWER, Direction.SOUTH, 3),
    LOWER_SOUTH_8(Kind.LOWER, Direction.SOUTH, 8),
    LOWER_SOUTH_9(Kind.LOWER, Direction.SOUTH, 9),
    LOWER_SOUTH_10(Kind.LOWER, Direction.SOUTH, 10),
    LOWER_SOUTH_11(Kind.LOWER, Direction.SOUTH, 11),
    LOWER_WEST_0(Kind.LOWER, Direction.WEST, 0),
    LOWER_WEST_1(Kind.LOWER, Direction.WEST, 1),
    LOWER_WEST_2(Kind.LOWER, Direction.WEST, 2),
    LOWER_WEST_3(Kind.LOWER, Direction.WEST, 3),
    LOWER_WEST_4(Kind.LOWER, Direction.WEST, 4),
    LOWER_WEST_5(Kind.LOWER, Direction.WEST, 5),
    LOWER_WEST_6(Kind.LOWER, Direction.WEST, 6),
    LOWER_WEST_7(Kind.LOWER, Direction.WEST, 7),
    UPPER_NORTH_0(Kind.UPPER, Direction.NORTH, 0),
    UPPER_NORTH_1(Kind.UPPER, Direction.NORTH, 1),
    UPPER_NORTH_2(Kind.UPPER, Direction.NORTH, 2),
    UPPER_NORTH_3(Kind.UPPER, Direction.NORTH, 3),
    UPPER_NORTH_8(Kind.UPPER, Direction.NORTH, 8),
    UPPER_NORTH_9(Kind.UPPER, Direction.NORTH, 9),
    UPPER_NORTH_10(Kind.UPPER, Direction.NORTH, 10),
    UPPER_NORTH_11(Kind.UPPER, Direction.NORTH, 11),
    UPPER_EAST_0(Kind.UPPER, Direction.EAST, 0),
    UPPER_EAST_1(Kind.UPPER, Direction.EAST, 1),
    UPPER_EAST_2(Kind.UPPER, Direction.EAST, 2),
    UPPER_EAST_3(Kind.UPPER, Direction.EAST, 3),
    UPPER_EAST_4(Kind.UPPER, Direction.EAST, 4),
    UPPER_EAST_5(Kind.UPPER, Direction.EAST, 5),
    UPPER_EAST_6(Kind.UPPER, Direction.EAST, 6),
    UPPER_EAST_7(Kind.UPPER, Direction.EAST, 7),
    UPPER_SOUTH_0(Kind.UPPER, Direction.SOUTH, 0),
    UPPER_SOUTH_2(Kind.UPPER, Direction.SOUTH, 2),
    UPPER_SOUTH_4(Kind.UPPER, Direction.SOUTH, 4),
    UPPER_SOUTH_6(Kind.UPPER, Direction.SOUTH, 6),
    UPPER_SOUTH_8(Kind.UPPER, Direction.SOUTH, 8),
    UPPER_SOUTH_10(Kind.UPPER, Direction.SOUTH, 10),
    UPPER_SOUTH_12(Kind.UPPER, Direction.SOUTH, 12),
    UPPER_SOUTH_14(Kind.UPPER, Direction.SOUTH, 14),
    UPPER_WEST_0(Kind.UPPER, Direction.WEST, 0),
    UPPER_WEST_1(Kind.UPPER, Direction.WEST, 1),
    UPPER_WEST_4(Kind.UPPER, Direction.WEST, 4),
    UPPER_WEST_5(Kind.UPPER, Direction.WEST, 5),
    UPPER_WEST_8(Kind.UPPER, Direction.WEST, 8),
    UPPER_WEST_9(Kind.UPPER, Direction.WEST, 9),
    UPPER_WEST_12(Kind.UPPER, Direction.WEST, 12),
    UPPER_WEST_13(Kind.UPPER, Direction.WEST, 13);

    public enum Kind { FLAT, RAMP, LOWER, UPPER }
    private final int mask;
    private final Kind kind;
    private final Direction uphill;
    PlayerTradeTunnelShape(int mask) { this.mask = mask; kind = Kind.FLAT; uphill = null; }
    PlayerTradeTunnelShape(Kind kind, Direction uphill, int mask) {
        this.mask = mask; this.kind = kind; this.uphill = uphill;
    }
    public static int bit(Direction direction) {
        return switch (direction) { case NORTH -> 1; case EAST -> 2; case SOUTH -> 4; case WEST -> 8; default -> 0; };
    }
    public Kind kind() { return kind; }
    public int mask() { return mask; }
    public boolean flat() { return kind == Kind.FLAT; }
    public Direction uphill() { return uphill; }
    /** The inclined arm is not a same-height network port. */
    public Direction gradePort() {
        if (flat() || kind == Kind.RAMP) throw new IllegalStateException("Not an incline endpoint");
        return kind == Kind.LOWER ? uphill : uphill.getOpposite();
    }
    /** Ordinary core and flange openings, including the inclined arm. */
    public int renderMask() { return flat() || kind == Kind.RAMP ? mask : mask | bit(gradePort()); }
    public Direction.Axis axis() {
        if (!flat()) return uphill.getAxis();
        return this == ISOLATED_X || (mask & 10) != 0 && (mask & 5) == 0 ? Direction.Axis.X : Direction.Axis.Z;
    }
    public boolean planarPort(Direction direction) {
        return (mask & bit(direction)) != 0;
    }
    public static PlayerTradeTunnelShape planar(int mask, Direction.Axis axis) {
        if (mask == 0) return axis == Direction.Axis.X ? ISOLATED_X : ISOLATED_Z;
        for (var shape : values()) if (shape.flat() && shape.mask == mask) return shape;
        throw new IllegalArgumentException("Invalid planar port mask " + mask);
    }
    public static PlayerTradeTunnelShape incline(Kind kind, Direction uphill, int mask) {
        for (var shape : values()) if (shape.kind == kind && shape.uphill == uphill && shape.mask == mask) return shape;
        throw new IllegalArgumentException("Invalid incline layout");
    }
    public PlayerTradeTunnelShape rotate(Rotation rotation) {
        int result = 0;
        for (var direction : Direction.Plane.HORIZONTAL) if ((mask & bit(direction)) != 0) result |= bit(rotation.rotate(direction));
        return flat() ? planar(result, rotation.rotate(Direction.get(Direction.AxisDirection.POSITIVE, axis())).getAxis())
            : incline(kind, rotation.rotate(uphill), result);
    }
    public PlayerTradeTunnelShape mirror(Mirror mirror) {
        int result = 0;
        for (var direction : Direction.Plane.HORIZONTAL) if ((mask & bit(direction)) != 0) result |= bit(mirror.mirror(direction));
        return flat() ? planar(result, axis()) : incline(kind, mirror.mirror(uphill), result);
    }
    @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}
