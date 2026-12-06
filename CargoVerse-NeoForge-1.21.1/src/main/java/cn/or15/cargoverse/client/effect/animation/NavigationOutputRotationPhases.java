package cn.or15.cargoverse.client.effect.animation;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.Collections;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;

/** Client-only continuous angles for a guide's output stage and its source-tree descendants. */
public final class NavigationOutputRotationPhases {
    private static final Map<KineticBlockEntity, ContinuousRotationPhase> PHASES = new WeakHashMap<>();
    private static final Map<KineticBlockEntity, SourceClassification> SOURCES = new WeakHashMap<>();
    private static long topologyRevision;

    public static void sourceUpdated(KineticBlockEntity blockEntity, BlockPos previousSource) {
        if (!Objects.equals(previousSource, blockEntity.source)) topologyRevision++;
    }

    public static void guideUpdated(NavigationGuideBlockEntity guide, float previousSpeed) {
        update(guide, previousSpeed, guide.outputSpeed());
    }

    public static void kineticUpdated(KineticBlockEntity blockEntity, float previousSpeed) {
        // The guide's ordinary kinetic speed is its INPUT stage; leave that clock unchanged.
        if (blockEntity instanceof NavigationGuideBlockEntity || previousSpeed == blockEntity.getSpeed()
            || blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide) return;
        if (!PHASES.containsKey(blockEntity) && !drivenByGuide(blockEntity)) return;
        update(blockEntity, previousSpeed, blockEntity.getSpeed());
    }

    private static void update(KineticBlockEntity blockEntity, float previousSpeed, float nextSpeed) {
        if (blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide) return;
        if (previousSpeed == nextSpeed) return;
        PHASES.computeIfAbsent(blockEntity, ignored -> new ContinuousRotationPhase())
            .changeSpeed(AnimationTickHolder.getRenderTime(blockEntity.getLevel()), previousSpeed, nextSpeed);
    }

    private static boolean drivenByGuide(KineticBlockEntity blockEntity) {
        long tick = blockEntity.getLevel().getGameTime();
        var cached = SOURCES.get(blockEntity);
        if (cached != null && cached.matches(tick, topologyRevision)) return cached.driven();
        var visited = Collections.newSetFromMap(new IdentityHashMap<KineticBlockEntity, Boolean>());
        var path = new ArrayList<KineticBlockEntity>();
        KineticBlockEntity current = blockEntity;
        boolean driven = false;
        while (current.hasSource() && visited.add(current)) {
            path.add(current);
            if (PHASES.containsKey(current)) { driven = true; break; }
            cached = SOURCES.get(current);
            if (cached != null && cached.matches(tick, topologyRevision)) { driven = cached.driven(); break; }
            var level = current.getLevel();
            if (level == null || !level.isLoaded(current.source)
                || !(level.getBlockEntity(current.source) instanceof KineticBlockEntity parent)) break;
            if (parent instanceof NavigationGuideBlockEntity) {
                // Only horizontal outputs, never the input shaft below the guide.
                var delta = current.getBlockPos().subtract(parent.getBlockPos());
                driven = delta.getY() == 0 && delta.distManhattan(BlockPos.ZERO) == 1;
                break;
            }
            current = parent;
        }
        // Compress both positive and negative paths for this tick/source revision. In particular,
        // unrelated long Create chains must not be re-walked once for every member's speed packet.
        var classification = new SourceClassification(tick, topologyRevision, driven);
        SOURCES.put(blockEntity, classification);
        for (var member : path) SOURCES.put(member, classification);
        return driven;
    }

    // Primitive metadata only: values cannot retain weak entity keys or worlds.
    private record SourceClassification(long tick, long revision, boolean driven) {
        private boolean matches(long currentTick, long currentRevision) {
            return tick == currentTick && revision == currentRevision;
        }
    }

    public static boolean tracked(KineticBlockEntity blockEntity) { return PHASES.containsKey(blockEntity); }

    public static float angleDegrees(KineticBlockEntity blockEntity, float speed, float positionOffset) {
        var phase = PHASES.get(blockEntity);
        double time = AnimationTickHolder.getRenderTime(blockEntity.getLevel());
        return phase == null ? NavigationGuideCogAnimation.angleDegrees((float) time, speed, positionOffset)
            : phase.angleDegrees(time, speed, positionOffset);
    }

    public static float instanceOffset(KineticBlockEntity blockEntity, float instanceSpeed) {
        if (blockEntity instanceof NavigationGuideBlockEntity || blockEntity.getLevel() == null) return 0;
        var phase = PHASES.get(blockEntity);
        if (phase == null) return 0;
        // Flywheel's shader clock comes from LevelRenderer, not Catnip's animation tick holder.
        // Convert the same continuous phase into that clock rather than assuming equal epochs.
        double referenceTime = AnimationTickHolder.getRenderTime(blockEntity.getLevel());
        double flywheelTime = Minecraft.getInstance().levelRenderer.getTicks()
            + AnimationTickHolder.getPartialTicks(blockEntity.getLevel());
        return phase.offsetForClock(referenceTime, flywheelTime, blockEntity.getSpeed(), instanceSpeed);
    }

    private NavigationOutputRotationPhases() {}
}
