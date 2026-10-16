package cn.or15.cargoverse.block;

import java.util.HashSet;
import java.util.Set;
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
        boolean sameBlock = previous.is(replacement.getBlock());
        if (level.isClientSide || sameBlock
            && (!previous.getValue(part).equals(controller)
                || replacement.getValue(part).equals(controller))) return;

        Set<RemovalKey> removals = REMOVALS.get();
        RemovalKey key = new RemovalKey(level, position.apply(controller).immutable());
        if (!removals.add(key)) return;
        try {
            onRemoved.run();
            for (T member : parts) {
                BlockPos target = position.apply(member);
                if (target.equals(changedPos) || !level.getChunkSource().hasChunk(
                    target.getX() >> 4, target.getZ() >> 4)) continue;
                if (level.getBlockState(target).equals(previous.setValue(part, member))) {
                    level.removeBlock(target, false);
                }
            }
            // BaseEntityBlock only removes the old entity when the block type changes.
            if (sameBlock) level.removeBlockEntity(changedPos);
        } finally {
            removals.remove(key);
            if (removals.isEmpty()) REMOVALS.remove();
        }
    }

    private record RemovalKey(Level level, BlockPos controllerPos) {}
}
