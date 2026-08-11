package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.menu.ShipSensorMenu;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractShipSensorBlockEntity extends BlockEntity implements MenuProvider {
    private static final int DEFAULT_SCAN_WIDTH = 64;
    private static final int MIN_SCAN_WIDTH = 1;
    private static final int MAX_SCAN_WIDTH = 64;
    private static final long MIN_RESCAN_COOLDOWN_TICKS = 20L;

    protected int scanWidthX = DEFAULT_SCAN_WIDTH;
    protected int scanWidthY = DEFAULT_SCAN_WIDTH;
    protected int scanWidthZ = DEFAULT_SCAN_WIDTH;
    protected int scanOffsetX = 0;
    protected int scanOffsetY = 0;
    protected int scanOffsetZ = 0;
    protected String sensorId = "";
    protected String tradePointId = "";
    protected String cachedTradePointDefinitionId = "";
    protected long lastScanGameTime = -1L;
    protected long primaryShipId = -1L;
    protected int shipCount = 0;
    protected final List<CompoundTag> candidates = new ArrayList<>();
    protected CompoundTag primaryData = new CompoundTag();

    protected AbstractShipSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public void scanNearbyShips(ServerLevel level) {
        long gameTime = level.getGameTime();
        if (this.lastScanGameTime >= 0L && gameTime - this.lastScanGameTime < MIN_RESCAN_COOLDOWN_TICKS) {
            return;
        }

        List<ShipSensorScanResult> ordered = ShipSensorScanService.scan(level, this.worldPosition,
            this.scanWidthX, this.scanWidthY, this.scanWidthZ,
            this.scanOffsetX, this.scanOffsetY, this.scanOffsetZ);

        this.shipCount = ordered.size();
        this.primaryShipId = ordered.isEmpty() ? -1L : ordered.get(0).shipId();
        this.lastScanGameTime = gameTime;
        this.candidates.clear();
        this.primaryData = new CompoundTag();

        for (int i = 0; i < ordered.size(); i++) {
            CompoundTag candidate = buildCandidateTag(ordered.get(i));
            this.candidates.add(candidate);
            if (i == 0) {
                this.primaryData = candidate.copy();
            }
        }
    }

    public void setScanRadius(int newRadius) {
        int width = clampScanWidth(newRadius);
        this.scanWidthX = width;
        this.scanWidthY = width;
    }

    public void setScanHeight(int newHeight) {
        this.scanWidthZ = clampScanWidth(newHeight);
    }

    public void setScanWidths(int widthX, int widthY, int widthZ) {
        this.scanWidthX = clampScanWidth(widthX);
        this.scanWidthY = clampScanWidth(widthY);
        this.scanWidthZ = clampScanWidth(widthZ);
    }

    public int getScanOffsetX() {
        return this.scanOffsetX;
    }

    public int getScanOffsetY() {
        return this.scanOffsetY;
    }

    public int getScanOffsetZ() {
        return this.scanOffsetZ;
    }

    public void setScanOffsetX(int scanOffsetX) {
        this.scanOffsetX = clampOffset(scanOffsetX);
    }

    public void setScanOffsetY(int scanOffsetY) {
        this.scanOffsetY = clampOffset(scanOffsetY);
    }

    public void setScanOffsetZ(int scanOffsetZ) {
        this.scanOffsetZ = clampOffset(scanOffsetZ);
    }

    public void setSensorId(String newSensorId) {
        if (newSensorId == null) {
            this.sensorId = "";
            return;
        }
        String normalized = newSensorId.trim();
        this.sensorId = normalized.length() > 64 ? normalized.substring(0, 64) : normalized;
    }

    public String getTradePointId() {
        return this.tradePointId;
    }

    public void setTradePointId(String newTradePointId) {
        this.tradePointId = TradePointIds.normalize(newTradePointId);
    }

    public void setScanParametersAndRescan(ServerLevel level, String newSensorId, String newTradePointId, int newRadius, int newHeight) {
        setSensorId(newSensorId);
        setTradePointId(newTradePointId);
        syncTradePointDefinitionCache(level);
        setScanRadius(newRadius);
        setScanHeight(newHeight);
        scanNearbyShips(level);
        markUpdated();
    }

    protected abstract CompoundTag buildCandidateTag(ShipSensorScanResult scanned);

    protected abstract Component getDisplayTitle();

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ShipSensorPersistence.write(tag, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ShipSensorPersistence.read(tag, this);
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public CompoundTag getPrimaryData() {
        return this.primaryData.copy();
    }

    public int getScanRadius() {
        return Math.max(this.scanWidthX, this.scanWidthY);
    }

    public int getScanHeight() {
        return this.scanWidthZ;
    }

    public int getScanWidthX() {
        return this.scanWidthX;
    }

    public int getScanWidthY() {
        return this.scanWidthY;
    }

    public int getScanWidthZ() {
        return this.scanWidthZ;
    }

    public String getSensorId() {
        return this.sensorId;
    }

    public long getPrimaryShipId() {
        return this.primaryShipId;
    }

    public int getShipCount() {
        return this.shipCount;
    }

    public List<CompoundTag> getCandidates() {
        List<CompoundTag> out = new ArrayList<>();
        for (CompoundTag candidate : this.candidates) {
            out.add(candidate.copy());
        }
        return out;
    }

    @Override
    public Component getDisplayName() {
        return getDisplayTitle();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShipSensorMenu(containerId, inventory, this.worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    static int clampOffset(int value) {
        return Math.max(-64, Math.min(64, value));
    }

    protected int defaultScanWidth() {
        return DEFAULT_SCAN_WIDTH;
    }

    protected int defaultScanHeight() {
        return DEFAULT_SCAN_WIDTH;
    }

    static int clampScanWidth(int value) {
        return Math.max(MIN_SCAN_WIDTH, Math.min(MAX_SCAN_WIDTH, value));
    }

    protected String effectiveTradePointId() {
        return this.tradePointId;
    }

    public boolean isTradePointBound() {
        if (this.tradePointId.isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointRegistrationService.isActive(serverLevel, effectiveTradePointId());
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    protected void syncTradePointDefinitionCache() {
        if (this.level instanceof ServerLevel serverLevel) {
            syncTradePointDefinitionCache(serverLevel);
        }
    }

    protected void syncTradePointDefinitionCache(ServerLevel serverLevel) {
        if (this.tradePointId.isBlank()) {
            return;
        }
        String resolved = TradePointRegistrationService.registeredDefinitionId(serverLevel, effectiveTradePointId());
        if (!resolved.equals(this.cachedTradePointDefinitionId)) {
            this.cachedTradePointDefinitionId = resolved;
            setChanged();
        }
    }

}
