package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import net.minecraft.core.Direction;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/** Narrow Create adapter, used symmetrically to avoid reverse-powering the guide from its outputs. */
public final class NavigationGuideKinetics {
    // One index per network, shared by guides. Position-only values cannot retain the weak key/world.
    // Server-thread only; validate live membership and sources on every actual speed update.
    private static final Map<KineticNetwork, NavigationKineticSourceIndex> SOURCE_INDICES = new WeakHashMap<>();
    public static float modifier(NavigationGuideBlockEntity guide, KineticBlockEntity other,
                                 boolean fromGuide) {
        var delta = other.getBlockPos().subtract(guide.getBlockPos());
        if (delta.distManhattan(net.minecraft.core.BlockPos.ZERO) != 1) return 0;
        Direction side = Direction.getNearest(delta.getX(), delta.getY(), delta.getZ());
        var state = other.getBlockState();
        if (!(state.getBlock() instanceof IRotate rotate)) return 0;
        if (side == Direction.DOWN) {
            return rotate.hasShaftTowards(other.getLevel(), other.getBlockPos(), state, Direction.UP) ? 1 : 0;
        }
        if (!canOutputTo(guide, other)) return 0;
        // The guide's displayed cog is the output stage. Meshing reverses the adjacent cog.
        float factor = -guide.outputModifier();
        if (!fromGuide && !guide.hasBottomSource()) return 0;
        return fromGuide || factor == 0 ? factor : 1 / factor;
    }

    public static boolean canOutputTo(NavigationGuideBlockEntity guide, KineticBlockEntity other) {
        var delta = other.getBlockPos().subtract(guide.getBlockPos());
        var state = other.getBlockState();
        if (delta.getY() != 0 || delta.distManhattan(net.minecraft.core.BlockPos.ZERO) != 1
            || !ICogWheel.isSmallCog(state) || !(state.getBlock() instanceof IRotate rotate)
            || rotate.getRotationAxis(state) != Direction.Axis.Y || other.isSource()) return false;
        // An independently powered output is not a second input. Do not merge its source into our network.
        return !other.hasSource() || guide.getBlockPos().equals(other.source)
            || guide.hasNetwork() && java.util.Objects.equals(guide.network, other.network);
    }

    /** Rescales only source-tree descendants, retaining the input network and its capacity. */
    public static void rescaleOutputs(NavigationGuideBlockEntity guide, float ratio) {
        var network = guide.getOrCreateNetwork();
        var index = SOURCE_INDICES.computeIfAbsent(network, ignored -> new NavigationKineticSourceIndex());
        index.beginUpdate();
        // No callbacks or membership mutations during this scan; a full member-list copy is unnecessary.
        for (var member : network.members.keySet()) {
            if (member.getLevel() != guide.getLevel()
                || !member.hasSource() || member.isSource()) continue;
            index.observe(member.getBlockPos(), member.source);
        }
        index.finishUpdate();
        var changed = new ArrayList<KineticBlockEntity>();
        for (var position : index.descendantsOf(guide.getBlockPos())) {
            // Never force-load a chunk just to update a transmission.
            if (!guide.getLevel().isLoaded(position)
                || !(guide.getLevel().getBlockEntity(position) instanceof KineticBlockEntity member)
                || !network.members.containsKey(member)) continue;
            float previous = member.getSpeed();
            float nextSpeed = member.getTheoreticalSpeed() * ratio;
            if (member.getTheoreticalSpeed() == nextSpeed) continue;
            member.setSpeed(nextSpeed);
            member.onSpeedChanged(previous);
            changed.add(member);
        }
        if (changed.isEmpty()) return;
        // Stress is RPM-dependent; recompute it after changing all descendant speeds.
        network.updateNetwork();
        for (var member : changed) member.sendData();
    }
    private NavigationGuideKinetics() {}
}
