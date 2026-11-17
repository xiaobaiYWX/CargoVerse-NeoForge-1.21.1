package cn.or15.cargoverse.block;
import net.minecraft.core.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;

/** Structural model solids, clipped to assembly members and cached for four facings. */
final class ContainerLoaderShapes {
    private static final double[][] SOLIDS = {
        {0.625, 0.0, 0.375, 2.0, 0.75, 1.375},
        {-1.0, 0.0, 1.0, 0.625, 1.0, 2.0},
        {0.00625, 0.974112, 1.0, 0.61875, 1.150888, 1.0625},
        {0.00625, 0.948223, 1.0625, 0.61875, 1.301777, 1.125},
        {0.00625, 0.922335, 1.125, 0.61875, 1.452665, 1.1875},
        {0.00625, 0.896447, 1.1875, 0.61875, 1.603553, 1.25},
        {0.00625, 0.870558, 1.25, 0.61875, 1.750652, 1.3125},
        {0.00625, 0.84467, 1.3125, 0.61875, 1.750002, 1.375},
        {0.00625, 0.818782, 1.375, 0.61875, 1.724114, 1.4375},
        {0.00625, 0.808658, 1.4375, 0.61875, 1.698225, 1.5},
        {0.00625, 0.900544, 1.5, 0.61875, 1.672337, 1.5625},
        {0.00625, 1.051432, 1.5625, 0.61875, 1.646449, 1.625},
        {0.00625, 1.202321, 1.625, 0.61875, 1.62056, 1.6875},
        {0.00625, 1.353209, 1.6875, 0.61875, 1.594672, 1.75},
        {0.00625, 1.504097, 1.75, 0.61875, 1.568783, 1.77287},
        {0.625, 0.0, 1.375, 2.0, 1.1875, 2.0},
        {1.21875, 1.1875, 1.6875, 1.40625, 1.21875, 1.875},
        {0.0, 1.0, 1.3125, 0.625, 1.75, 2.0},
        {0.63125, 0.599112, 0.375, 1.99375, 0.775888, 0.4375},
        {0.63125, 0.448223, 0.4375, 1.99375, 0.801777, 0.5},
        {0.63125, 0.345803, 0.5, 1.99375, 0.827665, 0.5625},
        {0.63125, 0.354118, 0.5625, 1.99375, 0.853553, 0.625},
        {0.63125, 0.380007, 0.625, 1.99375, 0.879442, 0.6875},
        {0.63125, 0.405895, 0.6875, 1.99375, 0.90533, 0.75},
        {0.63125, 0.431783, 0.75, 1.99375, 0.931218, 0.8125},
        {0.63125, 0.457672, 0.8125, 1.99375, 0.957107, 0.875},
        {0.63125, 0.48356, 0.875, 1.99375, 0.982995, 0.9375},
        {0.63125, 0.509449, 0.9375, 1.99375, 1.008883, 1.0},
        {0.63125, 0.535337, 1.0, 1.99375, 1.034772, 1.0625},
        {0.63125, 0.561225, 1.0625, 1.99375, 1.06066, 1.125},
        {0.63125, 0.587114, 1.125, 1.99375, 1.086549, 1.1875},
        {0.63125, 0.613002, 1.1875, 1.99375, 1.112437, 1.25},
        {0.63125, 0.63889, 1.25, 1.99375, 1.138325, 1.3125},
        {0.63125, 0.664779, 1.3125, 1.99375, 1.164214, 1.375},
        {0.63125, 0.690667, 1.375, 1.99375, 1.180519, 1.4375},
        {0.63125, 0.716555, 1.4375, 1.99375, 1.124665, 1.5},
        {0.63125, 0.742444, 1.5, 1.99375, 0.973776, 1.5625},
        {0.63125, 0.768332, 1.5625, 1.99375, 0.822888, 1.581788},
        {0.6875, 1.174556, 1.40625, 1.9375, 1.262944, 1.4375},
        {0.6875, 1.148667, 1.4375, 1.9375, 1.302985, 1.5},
        {0.6875, 1.122779, 1.5, 1.9375, 1.283967, 1.5625},
        {0.6875, 1.115747, 1.5625, 1.9375, 1.258078, 1.625},
        {0.6875, 1.225648, 1.625, 1.9375, 1.23219, 1.627313}
    };
    private static final VoxelShape[][] CACHE = create();
    static VoxelShape get(ContainerLoaderBlock.Part part, Direction facing) {
        return CACHE[part.ordinal()][facing.get2DDataValue()];
    }
    private static VoxelShape[][] create() {
        var parts=ContainerLoaderBlock.Part.values();
        var result=new VoxelShape[parts.length][4];
        for(var part:parts) {
            var local=part.position(BlockPos.ZERO,Direction.NORTH);
            for(var facing:Direction.Plane.HORIZONTAL) {
                var offset=part.position(BlockPos.ZERO,facing);
                result[part.ordinal()][facing.get2DDataValue()] = cell(local, offset, facing);
            }
        }
        return result;
    }
    static VoxelShape cell(BlockPos local, BlockPos offset, Direction facing) {
        var cell = new AABB(local);
        var shape = Shapes.empty();
        for (var v : SOLIDS) {
            var solid = new AABB(v[0], v[1], v[2], v[3], v[4], v[5]);
            if (!solid.intersects(cell)) continue;
            var piece = solid.intersect(cell);
            var a = rotate(piece.minX, piece.minZ, facing);
            var b = rotate(piece.maxX, piece.maxZ, facing);
            shape = Shapes.or(shape, Shapes.box(Math.min(a[0],b[0])-offset.getX(), piece.minY-offset.getY(),
                Math.min(a[1],b[1])-offset.getZ(), Math.max(a[0],b[0])-offset.getX(), piece.maxY-offset.getY(),
                Math.max(a[1],b[1])-offset.getZ()));
        }
        return shape.optimize();
    }
    private static double[] rotate(double x,double z,Direction facing) {
            return switch(facing) {
                case EAST -> new double[]{1-z,x};
                case SOUTH -> new double[]{1-x,1-z};
                case WEST -> new double[]{z,1-x};
                default -> new double[]{x,z};
            };
    }
}
