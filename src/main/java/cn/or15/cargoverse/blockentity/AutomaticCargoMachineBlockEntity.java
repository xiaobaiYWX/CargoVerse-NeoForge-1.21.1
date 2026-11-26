package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.AutomaticCargoMachineBlock;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.physics.CargoOpticalBeam;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints;
import cn.or15.cargoverse.trade.AutomaticCargoUnloading;
import cn.or15.cargoverse.trade.AutomaticCargoLoading;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.trade.visual.CargoDroneVisuals;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class AutomaticCargoMachineBlockEntity extends SmartBlockEntity {
    public static final int MAX_RANGE = CargoOpticalBeam.MAX_RANGE;
    public static final int MAX_AMOUNT = 999;
    private static final int RETRY_INTERVAL = 10;
    private ScrollValueBehaviour range;
    private int amount = 1;
    private boolean existingOnly = true;
    private boolean fixedAmount;
    private AutomaticCargoLoading.Settings loadingSettings = AutomaticCargoLoading.Settings.EMPTY;
    private AutomaticCargoLoading.Settings flightSettings;
    private long activeCargoId;
    private long lastAttemptCargoId;
    private long nextAttemptTick;
    private CargoDroneFlight flight = CargoDroneFlight.IDLE;
    private float beamLength;

    public AutomaticCargoMachineBlockEntity(BlockPos pos, BlockState state) {
        super(((AutomaticCargoMachineBlock) state.getBlock()).blockEntityType(), pos, state);
    }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        range = new RangeBehaviour(this).between(1, MAX_RANGE).onlyActiveWhen(this::isStructureValid);
        range.value = MAX_RANGE;
        behaviours.add(range);
    }

    public Direction facing() { return getBlockState().getValue(AutomaticCargoMachineBlock.FACING); }
    public boolean isLoading() { return ((AutomaticCargoMachineBlock) getBlockState().getBlock()).isLoading(); }
    public int range() { return range.getValue(); }
    public void setRange(int value) { range.setValue(value); }
    public int amount() { return amount; }
    public boolean existingOnly() { return existingOnly; }
    public boolean fixedAmount() { return fixedAmount; }
    public AutomaticCargoLoading.Settings loadingSettings() { return loadingSettings; }
    public CargoDroneFlight flight() { return flight; }
    public float beamLength() { return beamEnabled() ? beamLength : 0; }

    private boolean powered() { return getBlockState().getValue(AutomaticCargoMachineBlock.POWERED); }

    private boolean beamEnabled() { return powered() || flight.startedTick() >= 0; }

    public void configure(boolean existingOnly, boolean fixedAmount, int amount) {
        this.existingOnly = existingOnly;
        this.fixedAmount = fixedAmount;
        this.amount = Math.clamp(amount, 1, MAX_AMOUNT);
        setChanged();
    }

    public void configureLoading(AutomaticCargoLoading.Settings settings) {
        if (loadingSettings.equals(settings)) return;
        loadingSettings = settings;
        nextAttemptTick = 0;
        setChanged();
    }

    /** The muzzle is the centre of the outer face of the authored detector. */
    public Vec3 beamStart() {
        return WorldUiSurfaceTransforms.modelPointToWorld(worldPosition, facing(), new Vec3(8, 10.5, 18.01));
    }

    @Override public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server) updatePower(server);
    }

    public void updatePower(ServerLevel server) {
        if (!isStructureValid() || !PlayerTradeFacilityAccess.isStatic(server, worldPosition)) return;
        boolean signal = server.hasNeighborSignal(worldPosition)
            || server.hasNeighborSignal(AutomaticCargoMachineBlock.cradle(worldPosition, getBlockState()));
        if (signal == powered()) return;
        server.setBlock(worldPosition, getBlockState().setValue(AutomaticCargoMachineBlock.POWERED, signal), Block.UPDATE_CLIENTS);
        if (signal) nextAttemptTick = 0;
        updateDetection(server);
        sendData();
    }

    @Override public void onLoad() {
        super.onLoad();
        CargoDroneVisuals.syncClientFlight(this);
    }

    @Override public void tick() {
        super.tick();
        if (!beamEnabled()) return;
        if (level instanceof ServerLevel server) {
            if (updateDetection(server)) sendData();
        } else if (level != null) {
            // Render against the client's current world and Sable geometry, independently of flight packets.
            beamLength = CargoOpticalBeam.trace(level, beamStart(), facing().getOpposite(), range()).length();
        }
    }

    private boolean updateDetection(ServerLevel server) {
        if (!beamEnabled()) {
            beamLength = 0;
            return false;
        }
        if (!isStructureValid() || !PlayerTradeFacilityAccess.isStatic(server, worldPosition)) {
            beamLength = 0;
            if (activeCargoId == 0) return false;
            activeCargoId = 0;
            flightSettings = null;
            flight = CargoDroneFlight.IDLE;
            return true;
        }
        var hit = CargoOpticalBeam.trace(server, beamStart(), facing().getOpposite(), range());
        beamLength = hit.length();
        long now = server.getGameTime();
        if (flight.active(now)) return false;
        var asset = hit.block() == null ? null : CargoInstanceRepository.get(server).peekAt(hit.block());
        long selectedCargoId = asset == null ? 0 : asset.containerId();
        if (activeCargoId != 0) {
            if (selectedCargoId == activeCargoId) {
                if (!isLoading()) AutomaticCargoUnloading.unload(server, this, activeCargoId);
                else if (loadingSettings == flightSettings)
                    AutomaticCargoLoading.transfer(server, worldPosition, activeCargoId, flightSettings, true);
            }
            activeCargoId = 0;
            flightSettings = null;
            flight = CargoDroneFlight.IDLE;
            if (powered()) startFlight(server, selectedCargoId, now);
            return true;
        }

        if (selectedCargoId == lastAttemptCargoId && now < nextAttemptTick) return false;
        return startFlight(server, selectedCargoId, now);
    }

    private boolean startFlight(ServerLevel server, long cargoId, long now) {
        lastAttemptCargoId = cargoId;
        nextAttemptTick = now + RETRY_INTERVAL;
        boolean collecting = !isLoading();
        if (cargoId == 0) return false;
        boolean ready = collecting ? AutomaticCargoUnloading.canUnload(server, this, cargoId)
            : AutomaticCargoLoading.transfer(server, worldPosition, cargoId, loadingSettings, false);
        if (!ready) return false;
        var target = CargoDroneVisuals.snapshotTarget(server, worldPosition, cargoId);
        if (target == null) return false;
        activeCargoId = cargoId;
        if (!collecting) flightSettings = loadingSettings;
        flight = new CargoDroneFlight(now, target, collecting);
        return true;
    }

    public boolean canConfigure(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.level() == level
            && player.distanceToSqr(worldPosition.getCenter()) <= 64 && isStructureValid()
            && PlayerTradeFacilityAccess.isStatic(player.serverLevel(), worldPosition);
    }

    @Override public boolean canPlayerUse(Player player) {
        return player instanceof ServerPlayer server ? canConfigure(server) : super.canPlayerUse(player);
    }

    public boolean isStructureValid() {
        if (level == null || isRemoved()) return false;
        var side = AutomaticCargoMachineBlock.cradle(worldPosition, getBlockState());
        return (!(level instanceof ServerLevel server) || PlayerTradeLogisticsEndpoints.loaded(server, side))
            && AutomaticCargoMachineBlock.matchesPart(
                getBlockState().setValue(AutomaticCargoMachineBlock.AUXILIARY, true), level.getBlockState(side));
    }

    @Override protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Amount", amount);
        tag.putBoolean("ExistingOnly", existingOnly);
        tag.putBoolean("FixedAmount", fixedAmount);
        if (!clientPacket && isLoading()) tag.put("LoadingSettings", loadingSettings.write());
        if (clientPacket) tag.put("Flight", flight.write());
    }

    @Override protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Older worlds wrote the custom slider's value separately.
        if (!tag.contains("ScrollValue")) range.value = tag.contains("Range") ? Math.clamp(tag.getInt("Range"), 1, MAX_RANGE) : MAX_RANGE;
        if (tag.contains("Amount")) amount = Math.clamp(tag.getInt("Amount"), 1, MAX_AMOUNT);
        if (tag.contains("ExistingOnly")) existingOnly = tag.getBoolean("ExistingOnly");
        fixedAmount = tag.getBoolean("FixedAmount");
        if (!clientPacket && isLoading()) loadingSettings = AutomaticCargoLoading.Settings.read(tag.getCompound("LoadingSettings"));
        if (clientPacket) {
            flight = CargoDroneFlight.read(tag.getCompound("Flight"));
            CargoDroneVisuals.syncClientFlight(this);
        }
    }

    private static final class RangeBehaviour extends ScrollValueBehaviour {
        private RangeBehaviour(AutomaticCargoMachineBlockEntity machine) {
            super(Component.translatable("screen.cargoverse.automatic_cargo_machine.range"), machine, new RangeValueBox());
        }

        @Override public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
            return new ValueSettingsBoard(label, max, 4,
                List.of(Component.translatable("screen.cargoverse.automatic_cargo_machine.blocks")),
                new ValueSettingsFormatter(settings -> Component.literal(Integer.toString(Math.max(1, settings.value())))));
        }

        @Override public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
            if (blockEntity.canPlayerUse(player)) super.setValueSettings(player, settings, ctrlDown);
        }
    }

    private static final class RangeValueBox extends ValueBoxTransform.Sided {
        @Override protected boolean isSideActive(BlockState state, Direction side) { return side == Direction.UP; }

        // The native Sided transform moves this point from the centre of the south face to the top.
        @Override protected Vec3 getSouthLocation() { return new Vec3(.5, .5, 1); }

        @Override public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack pose) {
            super.rotate(level, pos, state, pose);
            pose.mulPose(Axis.ZP.rotationDegrees(180 - state.getValue(AutomaticCargoMachineBlock.FACING).toYRot()));
        }
    }
}
