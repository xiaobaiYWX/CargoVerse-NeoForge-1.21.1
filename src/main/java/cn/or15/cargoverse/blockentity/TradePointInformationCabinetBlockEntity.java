package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointRegistrationAnchor;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointSnapshotFactory;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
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
    private static final int MAX_LEGACY_TERMINALS = 512;
    private String instanceId = "";
    private String tradePointId = "";
    private String tradePointDefinitionId = "";
    private String tradePointDisplayName = "";
    private long uiRevision;
    private int prosperityLevel;
    private long currentDayTradeValue;
    private long ticksPerDay = 24_000L;
    private final Set<BlockPos> legacyTerminalPositions = new LinkedHashSet<>();

    public TradePointInformationCabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_INFORMATION_CABINET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  TradePointInformationCabinetBlockEntity cabinet) {
        if (!(level instanceof ServerLevel serverLevel)
            || (serverLevel.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        cabinet.pruneBindings(serverLevel);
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

    private void pruneBindings(ServerLevel level) {
        String id = effectiveTradePointId();
        var data = TradePointEconomySavedData.get(level);
        for (BlockPos pos : data.boundTerminals(id)) {
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            if (!(level.getBlockEntity(pos) instanceof TradePointInstanceBindingTarget target)
                || !id.equals(target.boundTradePointInstanceId())) data.removeTerminal(id, pos);
        }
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
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        ResourceLocation parsed = ResourceLocation.tryParse(
            normalizeDefinition(definitionId));
        if (parsed == null
            || !TradePointDefinitionReloadListener.INSTANCE.contains(parsed)) return false;
        String normalized = parsed.toString();
        if (!TradePointRegistrationService.applyDefinition(serverLevel,
            effectiveTradePointId(), parsed, this.worldPosition)) return false;
        this.tradePointDefinitionId = normalized;
        TradePointStructureInstanceSavedData.get(serverLevel)
            .updateDefinition(effectiveTradePointId(), normalized);
        refreshDisplay();
        markUpdated();
        return true;
    }

    @Override
    public void bindTradePointRegistration(String instanceId,
                                           String tradePointDefinitionId) {
        String normalizedInstanceId = TradePointIds.normalize(instanceId);
        if (normalizedInstanceId.isBlank() || hasTradePointDefinition()) return;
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
        if (this.level instanceof ServerLevel serverLevel && !legacyTerminalPositions.isEmpty()) {
            var data = TradePointEconomySavedData.get(serverLevel);
            legacyTerminalPositions.forEach(pos -> data.addTerminal(effectiveTradePointId(), pos));
            legacyTerminalPositions.clear();
            setChanged();
        }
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

    public long currentDayTradeValue() {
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
        tag.putLong("UiDailyTradeValue", this.currentDayTradeValue);
        tag.putLong("UiTicksPerDay", this.ticksPerDay);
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
        this.currentDayTradeValue = Math.max(0L, tag.getLong("UiDailyTradeValue"));
        this.ticksPerDay = tag.contains("UiTicksPerDay")
            ? Math.max(1L, tag.getLong("UiTicksPerDay")) : 24_000L;
        this.legacyTerminalPositions.clear();
        long[] positions = tag.getLongArray("ManuallyBoundTerminals");
        for (int index = 0; index < positions.length
            && index < MAX_LEGACY_TERMINALS; index++) {
            this.legacyTerminalPositions.add(BlockPos.of(positions[index]));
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
        long nextTradeValue = snapshot.currentDayTradeValue();
        long nextTicksPerDay = Math.max(1L, snapshot.ticksPerDay());
        if (nextDisplayName.equals(this.tradePointDisplayName)
            && nextProsperity == this.prosperityLevel
            && nextTradeValue == this.currentDayTradeValue
            && nextTicksPerDay == this.ticksPerDay) return;
        this.tradePointDisplayName = nextDisplayName;
        this.prosperityLevel = nextProsperity;
        this.currentDayTradeValue = nextTradeValue;
        this.ticksPerDay = nextTicksPerDay;
        this.uiRevision++;
        markUpdated();
    }

    private void clearDisplay() {
        if (this.tradePointDisplayName.isBlank() && this.prosperityLevel == 0
            && this.currentDayTradeValue == 0L
            && this.ticksPerDay == 24_000L) return;
        this.tradePointDisplayName = "";
        this.prosperityLevel = 0;
        this.currentDayTradeValue = 0L;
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

}
