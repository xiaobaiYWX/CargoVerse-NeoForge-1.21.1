package cn.or15.cargoverse.physics;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** First-hit beam against loaded world blocks and Sable structures. */
public final class CargoOpticalBeam {
    public static final int MAX_RANGE = 16;

    private CargoOpticalBeam() {}

    /** The same first-hit ray defines the displayed beam and the server's optical selection. */
    public static BeamHit trace(Level level, Vec3 start, Direction facing, int blocks) {
        var direction = Vec3.atLowerCornerOf(facing.getNormal());
        double range = Math.clamp(blocks, 1, MAX_RANGE);
        var from = BlockPos.containing(start);
        if (!loaded(level, from)) return new BeamHit(null, 0);

        var end = start.add(direction.scale(range));
        var to = BlockPos.containing(end);
        // The maximum range is one chunk wide, so only the endpoint can cross into another chunk.
        if (!loaded(level, to)) {
            var axis = facing.getAxis();
            int a = axis.choose(from.getX(), from.getY(), from.getZ());
            int b = axis.choose(to.getX(), to.getY(), to.getZ());
            int boundary = (Math.max(a, b) >> 4) << 4;
            range = Math.abs(axis.choose(start.x, start.y, start.z) - boundary) - .001;
            if (range <= 0) return new BeamHit(null, 0);
            end = start.add(direction.scale(range));
        }
        var hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.BLOCK) return new BeamHit(null, (float) range);

        double distance = Math.sqrt(Sable.HELPER.distanceSquaredWithSubLevels(level, start, hit.getLocation()));
        return new BeamHit(hit.getBlockPos(), (float) Math.min(range, distance));
    }

    private static boolean loaded(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
            : level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public record BeamHit(BlockPos block, float length) {}
}
