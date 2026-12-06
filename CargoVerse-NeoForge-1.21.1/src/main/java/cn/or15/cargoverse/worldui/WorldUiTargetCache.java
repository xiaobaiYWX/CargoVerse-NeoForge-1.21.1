package cn.or15.cargoverse.worldui;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One immutable geometry snapshot per live controller; values never retain their weak owner. */
public final class WorldUiTargetCache {
    private static final Map<BlockEntity, WorldUiTargetCache> TARGETS = new WeakHashMap<>();
    private Object layout;
    private double variant;
    private WorldUiTargetSnapshot snapshot;

    public static synchronized WorldUiTargetSnapshot snapshot(BlockEntity owner, ResourceLocation definition,
        long revision, double variant, Supplier<List<SurfaceAnchor>> build) {
        return TARGETS.computeIfAbsent(owner, ignored -> new WorldUiTargetCache()).get(
            owner.getBlockPos(), owner.getBlockState(), definition, revision, variant, build);
    }

    /** The layout key is an immutable block state; dynamic slider/module layouts use variant. */
    public WorldUiTargetSnapshot get(BlockPos pos, Object layout, ResourceLocation definition, long revision,
                                     double variant, Supplier<List<SurfaceAnchor>> build) {
        boolean geometryChanged = snapshot == null || this.layout != layout
            || Double.compare(this.variant, variant) != 0 || !snapshot.controllerPos().equals(pos)
            || !snapshot.definitionId().equals(definition);
        if (geometryChanged || snapshot.revision() != revision) {
            snapshot = new WorldUiTargetSnapshot(pos.immutable(), definition, revision,
                geometryChanged ? build.get() : snapshot.surfaces());
            this.layout = layout;
            this.variant = variant;
        }
        return snapshot;
    }
}
