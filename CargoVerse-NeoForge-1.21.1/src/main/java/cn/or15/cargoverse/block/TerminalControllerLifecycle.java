package cn.or15.cargoverse.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Shared whole-terminal removal and surviving-controller validity rules. */
public final class TerminalControllerLifecycle {
    private static final ThreadLocal<Set<RemovalKey>> REMOVALS =
        ThreadLocal.withInitial(HashSet::new);

    private TerminalControllerLifecycle() {}

    public static <T extends Comparable<T>> boolean hasController(
        BlockGetter level, BlockPos pos, BlockState expected,
        Property<T> part, T controller) {
        return expected.hasProperty(part) && expected.getValue(part).equals(controller)
            && level.getBlockState(pos).equals(expected);
    }

    public static <T extends Comparable<T>> void removeTerminal(Level level,
        BlockPos changedPos, BlockState previous, BlockState replacement,
        Property<T> part, T controller, Iterable<T> parts,
        Function<T, BlockPos> position) {
        removeTerminal(level, changedPos, previous, replacement, part,
            controller, parts, position, () -> {});
    }

    /** Runs domain cleanup once, then removes only this terminal's remaining parts. */
    public static <T extends Comparable<T>> void removeTerminal(Level level,
        BlockPos changedPos, BlockState previous, BlockState replacement,
        Property<T> part, T controller, Iterable<T> parts,
        Function<T, BlockPos> position, Runnable onRemoved) {
        removeTerminal(level, changedPos, previous, replacement, part, controller, parts, position, onRemoved, BlockState::equals);
    }

    public static <T extends Comparable<T>> void removeTerminal(Level level,
        BlockPos changedPos, BlockState previous, BlockState replacement,
        Property<T> part, T controller, Iterable<T> parts,
        Function<T, BlockPos> position, Runnable onRemoved, BiPredicate<BlockState, BlockState> matchesMember) {
        boolean sameBlock = previous.is(replacement.getBlock());
        if (level.isClientSide || sameBlock
            && (!previous.getValue(part).equals(controller)
                || replacement.getValue(part).equals(controller))) return;

        BlockPos controllerPos = position.apply(controller).immutable();
        if (REMOVALS.get().contains(new RemovalKey(level, controllerPos))) return;
        var members = new ArrayList<Member>();
        for (T member : parts) {
            members.add(new Member(position.apply(member), previous.setValue(part, member)));
        }
        removeMembers(level, controllerPos, changedPos, members, onRemoved, matchesMember);
        // BaseEntityBlock only removes the old entity when the block type changes.
        if (sameBlock) level.removeBlockEntity(changedPos);
    }

    /** Removes matching terminal members under the controller-scoped recursion guard. */
    private static void removeMembers(Level level, BlockPos controllerPos, BlockPos changedPos,
                                     Iterable<Member> members, Runnable onRemoved,
                                     BiPredicate<BlockState, BlockState> matchesMember) {
        mutateAssembly(level, controllerPos, () -> {
            onRemoved.run();
            for (Member member : members) {
                BlockPos target = member.pos();
                if (target.equals(changedPos) || !level.getChunkSource().hasChunk(
                    target.getX() >> 4, target.getZ() >> 4)) continue;
                if (matchesMember.test(member.expected(), level.getBlockState(target))) {
                    level.removeBlock(target, false);
                }
            }
        });
    }

    /** Prevents callbacks from recursively removing the same terminal. */
    private static void mutateAssembly(Level level, BlockPos controllerPos, Runnable mutation) {
        if (level.isClientSide) return;
        Set<RemovalKey> removals = REMOVALS.get();
        RemovalKey key = new RemovalKey(level, controllerPos.immutable());
        if (!removals.add(key)) return;
        try {
            mutation.run();
        } finally {
            removals.remove(key);
            if (removals.isEmpty()) REMOVALS.remove();
        }
    }

    private record Member(BlockPos pos, BlockState expected) {
        public Member {
            pos = pos.immutable();
        }
    }

    private record RemovalKey(Level level, BlockPos controllerPos) {}
}
