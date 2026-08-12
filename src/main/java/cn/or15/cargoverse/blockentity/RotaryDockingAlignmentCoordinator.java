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
    private static final long ENROLLMENT_TICKS = 5L;
    private static final double MAIN_ERROR_TIE_EPSILON = 1.0E-6D;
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
            group = new AlignmentGroup(level.getGameTime());
            groups.put(key, group);
        }
        group.participants.put(participant, Boolean.TRUE);
        group.passives.put(participant, (HeavyConnectionPointBlockEntity) second);
        participant.attachAlignment(key);
        return true;
    }

    static boolean align(ServerLevel level, RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        if (group == null) return false;
        if (!group.sealed) {
            // Give Sable endpoint registration and every Create network on this
            // structure pair a short deterministic window to enroll before guidance.
            // Selection therefore uses pre-guidance geometry, not block-entity tick order.
            if (level.getGameTime() <= group.createdTick + ENROLLMENT_TICKS) return true;
            if (!group.seal(level)) {
                discard(level, participant.alignmentKey(), group);
                return false;
            }
        }
        if (!group.hasValidHandle()) return false;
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
        return group != null && (!group.sealed || group.hasValidHandle());
    }

    static boolean alignmentComplete(ServerLevel level,
                                     RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        return group != null && group.sealed && group.hasValidHandle()
            && group.alignment.isDone();
    }

    static boolean mayPrepareFinalization(ServerLevel level,
                                          RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        return group != null && group.sealed && group.main == participant;
    }

    /** Ends physical guidance only; every participant commits its own final constraint later. */
    static boolean prepareFinalization(ServerLevel level,
                                       RotaryDockingConstraintController participant) {
        AlignmentGroup group = group(level, participant);
        if (group == null || !group.alignment.isDone()) return false;
        StructurePair key = participant.alignmentKey();
        if (group.handle != null && group.handle.isValid()) group.handle.remove();
        RotaryDockingConstraintController selectedMain = group.main;
        var members = java.util.List.copyOf(group.participants.keySet());
        FinalizationGroup finalization = new FinalizationGroup(selectedMain, members);
        for (RotaryDockingConstraintController member : members) {
            member.attachFinalization(finalization, member == selectedMain);
            if (selectedMain == null) member.rejectFinal();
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
        boolean removedMain = group.main == participant;
        group.participants.remove(participant);
        group.passives.remove(participant);
        if (removedMain) {
            discard(level, key, group);
            return;
        }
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

    private static void discard(ServerLevel level, StructurePair key, AlignmentGroup group) {
        if (group.handle != null && group.handle.isValid()) group.handle.remove();
        for (RotaryDockingConstraintController member
            : java.util.List.copyOf(group.participants.keySet())) {
            member.detachAlignment();
        }
        Map<StructurePair, AlignmentGroup> groups = LEVELS.get(level);
        if (groups != null) {
            groups.remove(key);
            if (groups.isEmpty()) LEVELS.remove(level);
        }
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
        enum State {
            WAITING_FOR_MAIN,
            MAIN_LOCKED,
            MAIN_FAILED
        }

        private final RotaryDockingConstraintController main;
        private final Map<RotaryDockingConstraintController, Boolean> pending =
            new IdentityHashMap<>();
        private State state = State.WAITING_FOR_MAIN;

        FinalizationGroup(RotaryDockingConstraintController main,
                          java.util.List<RotaryDockingConstraintController> members) {
            this.main = main;
            for (RotaryDockingConstraintController member : members) {
                this.pending.put(member, Boolean.TRUE);
            }
        }

        State state() {
            return this.state;
        }

        boolean committed(RotaryDockingConstraintController member) {
            if (this.state == State.MAIN_FAILED) return false;
            if (member == this.main && this.state == State.WAITING_FOR_MAIN) {
                this.state = State.MAIN_LOCKED;
            }
            this.pending.remove(member);
            return true;
        }

        void aborted(RotaryDockingConstraintController member) {
            if (member == this.main) {
                this.fail();
            } else {
                this.pending.remove(member);
            }
        }

        void rejectAll() {
            this.fail();
        }

        private void fail() {
            if (this.state == State.MAIN_FAILED) return;
            this.state = State.MAIN_FAILED;
            for (RotaryDockingConstraintController member
                : java.util.List.copyOf(this.pending.keySet())) {
                member.markFinalRejected();
            }
        }
    }

    private static final class AlignmentGroup {
        private final long createdTick;
        private final Map<RotaryDockingConstraintController, Boolean> participants =
            new IdentityHashMap<>();
        private final Map<RotaryDockingConstraintController, HeavyConnectionPointBlockEntity> passives =
            new IdentityHashMap<>();
        private RotaryDockingAlignment alignment;
        private DockingEndpoint first;
        private DockingEndpoint second;
        private RotaryDockingConstraintController main;
        private boolean sealed;
        private FixedConstraintHandle handle;
        private long lastStepTick = Long.MIN_VALUE;

        private AlignmentGroup(long createdTick) {
            this.createdTick = createdTick;
        }

        private boolean hasValidHandle() {
            return this.handle != null && this.handle.isValid();
        }

        private boolean seal(ServerLevel level) {
            this.main = this.selectInitialMain(level);
            HeavyConnectionPointBlockEntity passive = this.passives.get(this.main);
            if (this.main == null || passive == null) return false;
            this.first = this.main.connector();
            this.second = passive;
            this.alignment = RotaryDockingAlignment.create(level, this.first, this.second);
            if (this.alignment == null) return false;
            this.handle = this.alignment.step(level, this.first, this.second);
            this.lastStepTick = level.getGameTime();
            this.sealed = this.handle != null;
            return this.sealed;
        }

        private RotaryDockingConstraintController selectInitialMain(ServerLevel level) {
            RotaryDockingConstraintController best = null;
            double bestError = Double.MAX_VALUE;
            for (RotaryDockingConstraintController member : this.participants.keySet()) {
                HeavyConnectionPointBlockEntity passive = this.passives.get(member);
                if (passive == null) continue;
                double error = RotaryDockingGeometry.captureError(
                    level, member.connector(), passive);
                if (error < bestError - MAIN_ERROR_TIE_EPSILON
                    || (Math.abs(error - bestError) <= MAIN_ERROR_TIE_EPSILON
                        && comparePosition(member, best) < 0)) {
                    best = member;
                    bestError = error;
                }
            }
            return best;
        }

        private static int comparePosition(RotaryDockingConstraintController first,
                                           RotaryDockingConstraintController second) {
            if (second == null) return -1;
            var a = first.connector().getBlockPos();
            var b = second.connector().getBlockPos();
            int x = Integer.compare(a.getX(), b.getX());
            if (x != 0) return x;
            int y = Integer.compare(a.getY(), b.getY());
            return y != 0 ? y : Integer.compare(a.getZ(), b.getZ());
        }
    }
}
