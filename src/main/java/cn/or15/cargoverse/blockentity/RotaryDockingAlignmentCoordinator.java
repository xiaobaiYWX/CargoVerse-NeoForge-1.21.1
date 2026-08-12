package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Owns one temporary alignment constraint per pair of physical structures. */
final class RotaryDockingAlignmentCoordinator {
    private static final UUID WORLD_BODY = new UUID(0L, 0L);
    private static final Map<ServerLevel, Map<StructurePair, AlignmentGroup>> LEVELS =
        new WeakHashMap<>();

    private RotaryDockingAlignmentCoordinator() {
    }

    static boolean capture(ServerLevel level, RotaryDockingConstraintController participant,
                           DockingEndpoint first, DockingEndpoint second) {
        StructurePair key = StructurePair.of(bodyId(first), bodyId(second));
        if (key == null) return false;
        Map<StructurePair, AlignmentGroup> groups = LEVELS.computeIfAbsent(
            level, ignored -> new java.util.HashMap<>());
        AlignmentGroup group = groups.get(key);
        if (group == null) {
            RotaryDockingAlignment alignment = RotaryDockingAlignment.create(level, first, second);
            if (alignment == null) return false;
            FixedConstraintHandle handle = alignment.step(level, first, second);
            if (handle == null) return false;
            group = new AlignmentGroup(alignment, handle, first, second, participant);
            groups.put(key, group);
        }
        group.participants.put(participant, Boolean.TRUE);
        participant.attachAlignment(key);
        return true;
    }

    static boolean align(ServerLevel level, RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        if (group == null || !group.hasValidHandle()) return false;
        if (group.alignment.isDone()) return true;
        long tick = level.getGameTime();
        if (group.lastStepTick == tick) return true;
        FixedConstraintHandle next = group.alignment.step(level, group.first, group.second);
        if (next == null) return false;
        FixedConstraintHandle previous = group.handle;
        group.handle = next;
        group.lastStepTick = tick;
        if (previous != null && previous.isValid()) previous.remove();
        return true;
    }

    static boolean hasTemporary(ServerLevel level,
                                RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        return group != null && group.hasValidHandle();
    }

    static boolean alignmentComplete(ServerLevel level,
                                     RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        return group != null && group.hasValidHandle() && group.alignment.isDone();
    }

    static boolean isMain(ServerLevel level, RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        return group != null && group.main == participant;
    }

    /** Ends physical guidance only; every participant commits its own final constraint later. */
    static boolean prepareFinalization(ServerLevel level,
                                       RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        if (group == null || !group.alignment.isDone()) return false;
        StructurePair key = participant.alignmentKey();
        if (group.handle != null && group.handle.isValid()) group.handle.remove();
        FinalizationGroup finalization = new FinalizationGroup(group.main);
        for (RotaryDockingConstraintController member
            : java.util.List.copyOf(group.participants.keySet())) {
            member.attachFinalization(finalization, member == group.main);
            member.detachAlignment();
        }
        Map<StructurePair, AlignmentGroup> groups = LEVELS.get(level);
        if (groups != null) {
            groups.remove(key);
            if (groups.isEmpty()) LEVELS.remove(level);
        }
        return true;
    }

    static void release(ServerLevel level, RotaryDockingConstraintController participant) {
        StructurePair key = participant.alignmentKey();
        participant.detachAlignment();
        if (key == null) return;
        Map<StructurePair, AlignmentGroup> groups = LEVELS.get(level);
        if (groups == null) return;
        AlignmentGroup group = groups.get(key);
        if (group == null) return;
        group.participants.remove(participant);
        if (!group.participants.isEmpty()) return;
        if (group.handle != null && group.handle.isValid()) group.handle.remove();
        groups.remove(key);
        if (groups.isEmpty()) LEVELS.remove(level);
    }

    private static AlignmentGroup group(ServerLevel level,
                                        RotaryDockingConstraintController participant) {
        StructurePair key = participant.alignmentKey();
        Map<StructurePair, AlignmentGroup> groups = LEVELS.get(level);
        AlignmentGroup group = key == null || groups == null ? null : groups.get(key);
        return group != null && group.participants.containsKey(participant) ? group : null;
    }

    private static UUID bodyId(DockingEndpoint endpoint) {
        SubLevel subLevel = endpoint.dockingSubLevel();
        UUID id = subLevel == null ? null : subLevel.getUniqueId();
        return id == null ? WORLD_BODY : id;
    }

    record StructurePair(UUID first, UUID second) {
        static StructurePair of(UUID first, UUID second) {
            if (first == null || second == null || first.equals(second)) return null;
            return compare(first, second) <= 0
                ? new StructurePair(first, second) : new StructurePair(second, first);
        }

        private static int compare(UUID first, UUID second) {
            int high = Long.compareUnsigned(first.getMostSignificantBits(),
                second.getMostSignificantBits());
            return high != 0 ? high : Long.compareUnsigned(first.getLeastSignificantBits(),
                second.getLeastSignificantBits());
        }
    }

    static final class FinalizationGroup {
        private final RotaryDockingConstraintController main;

        private FinalizationGroup(RotaryDockingConstraintController main) {
            this.main = main;
        }

        boolean mainLocked() {
            return this.main.isValid();
        }
    }

    private static final class AlignmentGroup {
        private final RotaryDockingAlignment alignment;
        private final DockingEndpoint first;
        private final DockingEndpoint second;
        private final RotaryDockingConstraintController main;
        private final Map<RotaryDockingConstraintController, Boolean> participants =
            new IdentityHashMap<>();
        private FixedConstraintHandle handle;
        private long lastStepTick = Long.MIN_VALUE;

        private AlignmentGroup(RotaryDockingAlignment alignment, FixedConstraintHandle handle,
                               DockingEndpoint first, DockingEndpoint second,
                               RotaryDockingConstraintController main) {
            this.alignment = alignment;
            this.handle = handle;
            this.first = first;
            this.second = second;
            this.main = main;
        }

        private boolean hasValidHandle() {
            return this.handle != null && this.handle.isValid();
        }
    }
}
