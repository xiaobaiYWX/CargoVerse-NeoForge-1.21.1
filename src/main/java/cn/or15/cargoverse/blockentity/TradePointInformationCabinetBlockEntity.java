package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointRegistrationAnchor;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointSnapshotFactory;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointStructureInstanceSavedData;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import cn.or15.cargoverse.block.TradePointInformationCabinetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.LinkedHashSet;
import java.util.Set;

/** Registration controller for the scene-sized trade-point information cabinet. */
public final class TradePointInformationCabinetBlockEntity extends BlockEntity
    implements TradePointRegistrationAnchor, WorldUiController {
    private static final String CARRY_ON_LOCK = "cargoverse:trade_point_information_cabinet";
    private static final int REFRESH_INTERVAL = 20;
    private static final int MAX_MANUALLY_BOUND_TERMINALS = 512;
    private String instanceId = "";
    private String tradePointId = "";
    private String tradePointDefinitionId = "";
    private String tradePointDisplayName = "";
    private long uiRevision;
    private int prosperityLevel;
    private double activity;
    private double activityDelta;
    private double currentDayTradeValue;
    private long ticksPerDay = 24_000L;
    private final Set<BlockPos> manuallyBoundTerminals = new LinkedHashSet<>();

    public TradePointInformationCabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_INFORMATION_CABINET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  TradePointInformationCabinetBlockEntity cabinet) {
        if (!(level instanceof ServerLevel serverLevel)
            || (serverLevel.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        cabinet.pruneManualBindings(serverLevel);
        cabinet.refreshDisplay();
    }

    @Override
    public String effectiveTradePointId() {
        ensureIds();
        return TradePointIds.effective(this.tradePointId);
    }

    public String tradePointId() {
        return effectiveTradePointId();
    }

    public boolean isStructureLocked() {
        return this.level instanceof ServerLevel serverLevel
            && TradePointStructureInstanceSavedData.get(serverLevel)
                .isGeneratedStructureInstance(effectiveTradePointId());
    }

    public Set<BlockPos> manuallyBoundTerminalPositions() {
        return Set.copyOf(this.manuallyBoundTerminals);
    }

    public boolean addManuallyBoundTerminal(BlockPos pos) {
        if (pos == null || this.manuallyBoundTerminals.size()
            >= MAX_MANUALLY_BOUND_TERMINALS
            || !this.manuallyBoundTerminals.add(pos.immutable())) {
            return false;
        }
        markUpdated();
        return true;
    }

    public void removeManuallyBoundTerminal(BlockPos pos) {
        if (pos != null && this.manuallyBoundTerminals.remove(pos)) markUpdated();
    }

    public int unbindAllManualTerminals() {
        if (!(this.level instanceof ServerLevel serverLevel)) return 0;
        int count = 0;
        for (BlockPos pos : Set.copyOf(this.manuallyBoundTerminals)) {
            // Explicit bulk unbinding and cabinet removal are rare operations.
            // Load the recorded chunks so an unloaded terminal cannot retain a
            // binding after the cabinet has discarded its reverse reference.
            serverLevel.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (serverLevel.getBlockEntity(pos)
                instanceof TradePointInstanceBindingTarget target
                && effectiveTradePointId().equals(
                    target.boundTradePointInstanceId())) {
                target.unbindTradePointInstance();
                count++;
            }
        }
        if (!this.manuallyBoundTerminals.isEmpty()) {
            this.manuallyBoundTerminals.clear();
            markUpdated();
        }
        return count;
    }

    private void pruneManualBindings(ServerLevel serverLevel) {
        boolean changed = this.manuallyBoundTerminals.removeIf(pos -> {
            if (!serverLevel.getChunkSource().hasChunk(pos.getX() >> 4,
                pos.getZ() >> 4)) return false;
            return !(serverLevel.getBlockEntity(pos)
                instanceof TradePointInstanceBindingTarget target)
                || !effectiveTradePointId().equals(
                    target.boundTradePointInstanceId());
        });
        if (changed) markUpdated();
    }

    public String tradePointDefinitionId() {
        return this.tradePointDefinitionId;
    }

    public boolean hasTradePointDefinition() {
        return !this.tradePointDefinitionId.isBlank();
    }

    /**
     * Rebinds this runtime UUID to one loaded trade-point definition.
     *
     * <p>The information cabinet is the sole registration anchor. Other
     * terminals only keep the UUID and resolve this definition through the
     * registration service.</p>
     */
    public boolean setTradePointDefinitionId(String definitionId) {
        if (isStructureLocked()) return false;
        ResourceLocation parsed = ResourceLocation.tryParse(
            normalizeDefinition(definitionId));
        if (parsed == null
            || !TradePointDefinitionReloadListener.INSTANCE.contains(parsed)) return false;
        String normalized = parsed.toString();
        if (normalized.equals(this.tradePointDefinitionId)) {
            registerDefinition();
            return true;
        }
        this.tradePointDefinitionId = normalized;
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointStructureInstanceSavedData.get(serverLevel)
                .updateDefinition(effectiveTradePointId(), normalized);
        }
        registerDefinition();
        refreshDisplay();
        markUpdated();
        return true;
    }

    @Override
    public void bindTradePointRegistration(String instanceId,
                                           String tradePointDefinitionId) {
        String normalizedInstanceId = TradePointIds.normalize(instanceId);
        if (normalizedInstanceId.isBlank()) return;
        String previousTradePointId = effectiveTradePointId();
        this.instanceId = normalizedInstanceId;
        this.tradePointId = normalizedInstanceId;
        this.tradePointDefinitionId = normalizeDefinition(tradePointDefinitionId);
        if (this.level instanceof ServerLevel serverLevel
            && !previousTradePointId.equals(effectiveTradePointId())) {
            TradePointRegistrationService.unregister(serverLevel,
                previousTradePointId, this.worldPosition);
        }
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointStructureInstanceSavedData.get(serverLevel)
                .updateDefinition(effectiveTradePointId(), this.tradePointDefinitionId);
        }
        registerDefinition();
        refreshDisplay();
        markUpdated();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ensureIds();
        registerDefinition();
        refreshDisplay();
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    public String tradePointDisplayName() {
        return this.tradePointDisplayName;
    }

    public int prosperityLevel() {
        return this.prosperityLevel;
    }

    public double activity() {
        return this.activity;
    }

    public double activityDelta() {
        return this.activityDelta;
    }

    public double currentDayTradeValue() {
        return this.currentDayTradeValue;
    }

    public long remainingTicks() {
        long period = Math.max(1L, this.ticksPerDay);
        long gameTime = this.level == null ? 0L : this.level.getGameTime();
        long progress = Math.floorMod(gameTime, period);
        return progress == 0L ? period : period - progress;
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return this.level != null && TradePointInformationCabinetBlock.isComplete(
            this.level, this.worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        net.minecraft.core.Direction facing = state.hasProperty(
            TradePointInformationCabinetBlock.FACING)
            ? state.getValue(TradePointInformationCabinetBlock.FACING)
            : net.minecraft.core.Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            TradePointInformationCabinetWorldUi.DEFINITION_ID, this.uiRevision, 0,
            () -> TradePointInformationCabinetSurfaces.create(this.worldPosition, facing));
    }

    public void unregisterDefinition() {
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointRegistrationService.unregister(serverLevel,
                effectiveTradePointId(), this.worldPosition);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ensureIds();
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("InstanceId", this.instanceId);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("TradePointDefinitionId", this.tradePointDefinitionId);
        tag.putString("UiTradePointDisplayName", this.tradePointDisplayName);
        tag.putLong("UiRevision", this.uiRevision);
        tag.putInt("UiProsperityLevel", this.prosperityLevel);
        tag.putDouble("UiActivity", this.activity);
        tag.putDouble("UiActivityDelta", this.activityDelta);
        tag.putDouble("UiCurrentDayTradeValue", this.currentDayTradeValue);
        tag.putLong("UiTicksPerDay", this.ticksPerDay);
        tag.putLongArray("ManuallyBoundTerminals", this.manuallyBoundTerminals
            .stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.instanceId = TradePointIds.normalize(tag.getString("InstanceId"));
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.tradePointDefinitionId = normalizeDefinition(
            tag.getString("TradePointDefinitionId"));
        this.tradePointDisplayName = normalizeDisplayName(
            tag.getString("UiTradePointDisplayName"));
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.prosperityLevel = Math.max(0, Math.min(5,
            tag.getInt("UiProsperityLevel")));
        this.activity = finiteNonNegative(tag.getDouble("UiActivity"));
        this.activityDelta = finiteSignedUnit(tag.getDouble("UiActivityDelta"));
        this.currentDayTradeValue = finiteNonNegative(
            tag.getDouble("UiCurrentDayTradeValue"));
        this.ticksPerDay = tag.contains("UiTicksPerDay")
            ? Math.max(1L, tag.getLong("UiTicksPerDay")) : 24_000L;
        this.manuallyBoundTerminals.clear();
        long[] positions = tag.getLongArray("ManuallyBoundTerminals");
        for (int index = 0; index < positions.length
            && index < MAX_MANUALLY_BOUND_TERMINALS; index++) {
            this.manuallyBoundTerminals.add(BlockPos.of(positions[index]));
        }
        ensureIds();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void ensureIds() {
        if (this.instanceId == null || this.instanceId.isBlank()) {
            this.instanceId = UUID.randomUUID().toString();
            setChanged();
        }
        if (this.tradePointId == null || this.tradePointId.isBlank()) {
            this.tradePointId = TradePointIds.generated(this.instanceId);
            setChanged();
        }
        this.tradePointDefinitionId = normalizeDefinition(this.tradePointDefinitionId);
    }

    private void registerDefinition() {
        if (!this.tradePointDefinitionId.isBlank()
            && this.level instanceof ServerLevel serverLevel) {
            TradePointRegistrationService.register(serverLevel,
                effectiveTradePointId(), this.tradePointDefinitionId,
                this.worldPosition);
        }
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        if (!TradePointRegistrationService.isActive(serverLevel,
            effectiveTradePointId())) {
            clearDisplay();
            return;
        }
        var snapshot = TradePointSnapshotFactory.create(serverLevel,
            effectiveTradePointId());
        String nextDisplayName = normalizeDisplayName(snapshot.displayName());
        int nextProsperity = Math.max(0, Math.min(5,
            snapshot.prosperityLevel()));
        double nextActivity = finiteNonNegative(snapshot.activity());
        double nextTradeValue = finiteNonNegative(snapshot.currentDayTradeValue());
        long nextTicksPerDay = Math.max(1L, snapshot.ticksPerDay());
        if (nextDisplayName.equals(this.tradePointDisplayName)
            && nextProsperity == this.prosperityLevel
            && Double.compare(nextActivity, this.activity) == 0
            && Double.compare(nextTradeValue, this.currentDayTradeValue) == 0
            && nextTicksPerDay == this.ticksPerDay) return;
        if (Double.compare(nextActivity, this.activity) != 0) {
            this.activityDelta = finiteSignedUnit(nextActivity - this.activity);
        }
        this.tradePointDisplayName = nextDisplayName;
        this.prosperityLevel = nextProsperity;
        this.activity = nextActivity;
        this.currentDayTradeValue = nextTradeValue;
        this.ticksPerDay = nextTicksPerDay;
        this.uiRevision++;
        markUpdated();
    }

    private void clearDisplay() {
        if (this.tradePointDisplayName.isBlank() && this.prosperityLevel == 0
            && this.activity == 0.0D && this.activityDelta == 0.0D
            && this.currentDayTradeValue == 0.0D
            && this.ticksPerDay == 24_000L) return;
        this.tradePointDisplayName = "";
        this.prosperityLevel = 0;
        this.activity = 0.0D;
        this.activityDelta = 0.0D;
        this.currentDayTradeValue = 0.0D;
        this.ticksPerDay = 24_000L;
        this.uiRevision++;
        markUpdated();
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private static String normalizeDefinition(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        if (normalized.length() > 256) normalized = normalized.substring(0, 256);
        return normalized;
    }

    private static String normalizeDisplayName(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        return normalized.length() <= 128
            ? normalized : normalized.substring(0, 128);
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static double finiteSignedUnit(double value) {
        return Double.isFinite(value) ? Math.max(-1.0D, Math.min(1.0D, value)) : 0.0D;
    }
}
