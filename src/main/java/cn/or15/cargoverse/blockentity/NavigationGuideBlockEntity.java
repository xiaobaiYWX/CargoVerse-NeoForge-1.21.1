package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.navigation.NavigationGuideHeading;
import cn.or15.cargoverse.navigation.NavigationGuideKinetics;
import cn.or15.cargoverse.navigation.NavigationGuideOutputSpeed;
import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import cn.or15.cargoverse.navigation.NavigationPidController;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.createmod.catnip.animation.LerpedFloat;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.Tag;

/** Passive variable-sign transmission: output loads remain on the input network. */
public final class NavigationGuideBlockEntity extends KineticBlockEntity {
    private static final double TICK_SECONDS = 1.0D / 20.0D;
    private static final double POINTER_CHASE_SPEED = 0.8D;
    private GlobalPos destination;
    private NavigationPidSettings pidSettings = NavigationPidSettings.DEFAULT;
    private final NavigationPidController controller = new NavigationPidController();
    private float heading;
    private float outputModifier;
    private final LerpedFloat arrowAngle = LerpedFloat.angular()
        .chase(0.0D, POINTER_CHASE_SPEED, LerpedFloat.Chaser.EXP);

    public NavigationGuideBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NAVIGATION_GUIDE.get(), pos, state);
    }
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}
    @Override public float calculateStressApplied() { return lastStressApplied = 0.0F; }
    @Override public float calculateAddedStressCapacity() { return lastCapacityProvided = 0.0F; }
    public GlobalPos destination() { return destination; }
    public NavigationPidSettings pidSettings() { return pidSettings; }
    public void setPidSettings(NavigationPidSettings settings) {
        if (pidSettings.equals(settings)) return;
        pidSettings = java.util.Objects.requireNonNull(settings);
        controller.reset();
        setChanged();
        sendData();
    }
    public boolean setDestination(GlobalPos destination) {
        if (level instanceof ServerLevel serverLevel && destination != null
            && (!destination.dimension().equals(serverLevel.dimension())
                || !serverLevel.isInWorldBounds(destination.pos()))) return false;
        if (java.util.Objects.equals(this.destination, destination)) return true;
        this.destination = destination;
        controller.reset();
        setChanged();
        sendData();
        return true;
    }
    public float outputSpeed() { return getSpeed() * outputModifier; }
    public float outputModifier() { return outputModifier; }
    public boolean hasBottomSource() { return hasSource() && worldPosition.below().equals(source); }

    @Override public boolean isCustomConnection(KineticBlockEntity other, BlockState state,
                                               BlockState otherState) {
        // Retain graph edges while disconnected so Create can walk and clear old downstream sources.
        return NavigationGuideKinetics.canOutputTo(this, other);
    }

    @Override public void tick() {
        super.tick();
        if (level instanceof ServerLevel serverLevel) {
            tickServer(serverLevel);
        } else if (level != null) {
            arrowAngle.tickChaser();
        }
    }

    private void tickServer(ServerLevel serverLevel) {
        var target = destination != null && destination.dimension().equals(serverLevel.dimension())
            ? destination : null;
        double error = NavigationGuideHeading.error(this, target);
        float nextHeading = Double.isFinite(error) ? (float) error : 0;
        float input = getTheoreticalSpeed();
        int output = NavigationGuideOutputSpeed.quantize(controller.outputSpeed(input,
            hasBottomSource() && getSpeed() != 0 && target != null, error, TICK_SECONDS, pidSettings), input);
        float nextModifier = input == 0 || !Float.isFinite(input) ? 0 : output / input;
        // Same integer RPM and unchanged input reproduce exactly the same Create transmission ratio.
        boolean speedChanged = nextModifier != outputModifier;
        if (speedChanged) updateTransmission(nextModifier);
        if (speedChanged || Math.abs(Mth.wrapDegrees(nextHeading - heading)) > 0.25F) {
            heading = nextHeading;
            // Heading and output modifier are transient client state, not persistent configuration.
            sendData();
        }
    }

    private void updateTransmission(float nextModifier) {
        if (hasNetwork() && outputModifier != 0 && nextModifier != 0
            && Math.signum(outputModifier) == Math.signum(nextModifier)) {
            float ratio = nextModifier / outputModifier;
            outputModifier = nextModifier;
            NavigationGuideKinetics.rescaleOutputs(this, ratio);
        } else {
            // The old graph must clear downstream sources before stopping or reversing.
            detachKinetics();
            outputModifier = nextModifier;
            attachKinetics();
        }
    }

    public float renderedHeading(float partialTick) {
        return arrowAngle.getValue(partialTick);
    }

    @Override protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("PidSettings", pidSettings.toTag());
        if (destination != null) tag.put("Destination", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, destination).getOrThrow());
        else tag.remove("Destination");
        if (clientPacket) { tag.putFloat("Heading", heading); tag.putFloat("OutputModifier", outputModifier); }
    }
    @Override protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        pidSettings = NavigationPidSettings.fromTag(tag.getCompound("PidSettings"));
        if (!clientPacket) controller.reset();
        destination = tag.contains("Destination", Tag.TAG_COMPOUND)
            ? readDestination(tag.getCompound("Destination")) : null;
        if (clientPacket) {
            heading = tag.getFloat("Heading");
            outputModifier = tag.getFloat("OutputModifier");
            arrowAngle.chase(heading, POINTER_CHASE_SPEED, LerpedFloat.Chaser.EXP);
        }
    }

    private static GlobalPos readDestination(CompoundTag tag) {
        return GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag).result().orElseGet(() -> {
            var previous = NavigationTarget.fromTag(tag);
            return previous == null ? null : previous.globalPos();
        });
    }
}
