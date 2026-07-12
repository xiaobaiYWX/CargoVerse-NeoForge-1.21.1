package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoSpatialIndex;
import cn.or15.vstrade.menu.ShipSensorMenu;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.trade.CargoTypePriceMultipliers;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import java.util.Comparator;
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
    protected String buyTypeMultipliersRaw = "";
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

        double centerX = this.worldPosition.getX() + 0.5D + this.scanOffsetX;
        double centerZ = this.worldPosition.getZ() + 0.5D + this.scanOffsetZ;
        double halfWidthX = this.scanWidthX / 2.0D;
        double halfWidthY = this.scanWidthY / 2.0D;
        double minY = this.worldPosition.getY() + this.scanOffsetY;
        double maxY = minY + this.scanWidthZ;
        double centerY = minY + this.scanWidthZ / 2.0D;

        CargoBoxSavedData metadataStore = CargoBoxSavedData.get(level);
        List<ScannedShip> ordered = new ArrayList<>();
        if (metadataStore != null) {
            double minX = centerX - halfWidthX;
            double maxX = centerX + halfWidthX;
            double minZ = centerZ - halfWidthY;
            double maxZ = centerZ + halfWidthY;
            for (CargoSpatialIndex.IndexedCargo entry : CargoSpatialIndex.query(level, metadataStore, minX, minY, minZ, maxX, maxY, maxZ)) {
                ScannedShip scanned = ScannedShip.fromCargoBox(entry.cargoBoxId(), entry.entry(), entry.physicsState(), centerX, centerY, centerZ);
                ordered.add(scanned);
            }
        }

        ordered.sort(Comparator.comparingDouble(ScannedShip::distance).thenComparingLong(ScannedShip::shipId));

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

    public String getBuyTypeMultipliersRaw() {
        return this.buyTypeMultipliersRaw;
    }

    public void setBuyTypeMultipliersRaw(String newBuyTypeMultipliersRaw) {
        this.buyTypeMultipliersRaw = CargoTypePriceMultipliers.normalize(newBuyTypeMultipliersRaw, 512);
    }

    public String getTradePointId() {
        return this.tradePointId;
    }

    public void setTradePointId(String newTradePointId) {
        this.tradePointId = normalizeTradePointId(newTradePointId);
    }

    public void setScanParametersAndRescan(ServerLevel level, String newSensorId, String newBuyTypeMultipliersRaw, String newTradePointId, int newRadius, int newHeight) {
        setSensorId(newSensorId);
        setBuyTypeMultipliersRaw(newBuyTypeMultipliersRaw);
        setTradePointId(newTradePointId);
        syncTradePointDefinitionCache(level);
        setScanRadius(newRadius);
        setScanHeight(newHeight);
        scanNearbyShips(level);
        markUpdated();
    }

    protected abstract CompoundTag buildCandidateTag(ScannedShip scanned);

    protected abstract Component getDisplayTitle();

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("SensorId", this.sensorId);
        tag.putString("BuyTypeMultipliersRaw", this.buyTypeMultipliersRaw);
        tag.putString("TradePointId", this.tradePointId);
        syncTradePointDefinitionCache();
        tag.putString("CachedTradePointDefinitionId", this.cachedTradePointDefinitionId);
        tag.putInt("ScanWidthX", this.scanWidthX);
        tag.putInt("ScanWidthY", this.scanWidthY);
        tag.putInt("ScanWidthZ", this.scanWidthZ);
        tag.putInt("ScanOffsetX", this.scanOffsetX);
        tag.putInt("ScanOffsetY", this.scanOffsetY);
        tag.putInt("ScanOffsetZ", this.scanOffsetZ);
        tag.putLong("LastScanGameTime", this.lastScanGameTime);
        tag.putLong("PrimaryShipId", this.primaryShipId);
        tag.putInt("ShipCount", this.shipCount);
        tag.put("PrimaryData", this.primaryData.copy());

        ListTag list = new ListTag();
        for (CompoundTag candidate : this.candidates) {
            list.add(candidate.copy());
        }
        tag.put("Candidates", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.sensorId = tag.getString("SensorId");
        this.buyTypeMultipliersRaw = CargoTypePriceMultipliers.normalize(tag.getString("BuyTypeMultipliersRaw"), 512);
        this.tradePointId = normalizeTradePointId(tag.getString("TradePointId"));
        this.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
        this.scanWidthX = clampScanWidth(tag.contains("ScanWidthX", Tag.TAG_INT) ? tag.getInt("ScanWidthX") : defaultScanWidth());
        this.scanWidthY = clampScanWidth(tag.contains("ScanWidthY", Tag.TAG_INT) ? tag.getInt("ScanWidthY") : defaultScanWidth());
        this.scanWidthZ = clampScanWidth(tag.contains("ScanWidthZ", Tag.TAG_INT) ? tag.getInt("ScanWidthZ") : defaultScanHeight());
        this.scanOffsetX = clampOffset(tag.contains("ScanOffsetX", Tag.TAG_INT) ? tag.getInt("ScanOffsetX") : 0);
        this.scanOffsetY = clampOffset(tag.contains("ScanOffsetY", Tag.TAG_INT) ? tag.getInt("ScanOffsetY") : 0);
        this.scanOffsetZ = clampOffset(tag.contains("ScanOffsetZ", Tag.TAG_INT) ? tag.getInt("ScanOffsetZ") : 0);
        this.lastScanGameTime = tag.getLong("LastScanGameTime");
        this.primaryShipId = tag.getLong("PrimaryShipId");
        this.shipCount = tag.getInt("ShipCount");
        this.primaryData = tag.contains("PrimaryData", Tag.TAG_COMPOUND) ? tag.getCompound("PrimaryData").copy() : new CompoundTag();

        this.candidates.clear();
        ListTag list = tag.getList("Candidates", Tag.TAG_COMPOUND);
        for (Tag entry : list) {
            if (entry instanceof CompoundTag candidate) {
                this.candidates.add(candidate.copy());
            }
        }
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

    protected record ScannedShip(
        long shipId,
        String slug,
        String rawSlug,
        String runtimeId,
        String ownerId,
        String presetId,
        String cargoType,
        String cargoLevel,
        double distance,
        double posX,
        double posY,
        double posZ,
        double velX,
        double velY,
        double velZ,
        double angVelX,
        double angVelY,
        double angVelZ,
        double rotX,
        double rotY,
        double rotZ,
        double rotW
    ) {
        static ScannedShip fromCargoBox(long cargoBoxId, CargoBoxSavedData.CargoBoxEntry metadata, CargoPhysicsAdapter.CargoPhysicsState physicsState, double centerX, double centerY, double centerZ) {
            BlockPos boxCenter = metadata.center();
            double posX = physicsState == null ? boxCenter.getX() + 0.5D : physicsState.posX();
            double posY = physicsState == null ? boxCenter.getY() + 0.5D : physicsState.posY();
            double posZ = physicsState == null ? boxCenter.getZ() + 0.5D : physicsState.posZ();
            double dx = posX - centerX;
            double dy = posY - centerY;
            double dz = posZ - centerZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            String displayName = metadata.customName() == null || metadata.customName().isBlank()
                ? metadata.presetId()
                : metadata.customName();

            return new ScannedShip(
                cargoBoxId,
                displayName,
                metadata.presetId(),
                metadata.runtimeId(),
                metadata.ownerId(),
                metadata.presetId(),
                metadata.cargoType(),
                metadata.cargoLevel(),
                distance,
                posX,
                posY,
                posZ,
                physicsState == null ? 0.0D : physicsState.velX(),
                physicsState == null ? 0.0D : physicsState.velY(),
                physicsState == null ? 0.0D : physicsState.velZ(),
                physicsState == null ? 0.0D : physicsState.angVelX(),
                physicsState == null ? 0.0D : physicsState.angVelY(),
                physicsState == null ? 0.0D : physicsState.angVelZ(),
                physicsState == null ? 0.0D : physicsState.rotX(),
                physicsState == null ? 0.0D : physicsState.rotY(),
                physicsState == null ? 0.0D : physicsState.rotZ(),
                physicsState == null ? 1.0D : physicsState.rotW()
            );
        }
    }

    private static int clampOffset(int value) {
        return Math.max(-64, Math.min(64, value));
    }

    protected int defaultScanWidth() {
        return DEFAULT_SCAN_WIDTH;
    }

    protected int defaultScanHeight() {
        return DEFAULT_SCAN_WIDTH;
    }

    private static int clampScanWidth(int value) {
        return Math.max(MIN_SCAN_WIDTH, Math.min(MAX_SCAN_WIDTH, value));
    }

    protected String effectiveTradePointId() {
        return this.tradePointId;
    }

    public boolean isTradePointBound() {
        if (this.tradePointId.isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointEconomyHelper.isTradePointActive(serverLevel, effectiveTradePointId());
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
        String resolved = TradePointEconomyHelper.ensureDefinitionRegistered(serverLevel, effectiveTradePointId(), this.cachedTradePointDefinitionId);
        if (!resolved.equals(this.cachedTradePointDefinitionId)) {
            this.cachedTradePointDefinitionId = resolved;
            setChanged();
        }
    }

    private static String normalizeTradePointId(String value) {
        if (value == null) {
            return "";
        }
        String normalized = value.trim();
        if (normalized.length() > 64) {
            normalized = normalized.substring(0, 64);
        }
        String oldGeneratedPrefix = "cargoverse:trade_point/";
        if (normalized.startsWith(oldGeneratedPrefix)) {
            normalized = normalized.substring(oldGeneratedPrefix.length()).trim();
            if (normalized.length() > 64) {
                normalized = normalized.substring(0, 64);
            }
        }
        return normalized;
    }

    private static String normalize(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static boolean isInside(ScannedShip scanned, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return scanned.posX() >= minX
            && scanned.posX() <= maxX
            && scanned.posY() >= minY
            && scanned.posY() <= maxY
            && scanned.posZ() >= minZ
            && scanned.posZ() <= maxZ;
    }
}
