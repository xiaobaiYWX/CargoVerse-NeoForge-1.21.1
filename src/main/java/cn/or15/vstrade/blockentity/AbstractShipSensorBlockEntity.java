package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.vs.VsJsApi;
import cn.or15.vstrade.ship.ShipMetadataSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.valkyrienskies.core.api.ships.Ship;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.or15.vstrade.menu.ShipSensorMenu;

public abstract class AbstractShipSensorBlockEntity extends BlockEntity implements MenuProvider {
    protected static final VsJsApi VS = new VsJsApi();
    private static final int DEFAULT_SCAN_RADIUS = 64;
    private static final int DEFAULT_SCAN_HEIGHT = 64;
    private static final int MIN_SCAN_RADIUS = 1;
    private static final int MAX_SCAN_RADIUS = 64;
    private static final int MIN_SCAN_HEIGHT = 1;
    private static final int MAX_SCAN_HEIGHT = 64;
    private static final int MAX_STORED_CANDIDATES = 3;
    private static final long MIN_RESCAN_COOLDOWN_TICKS = 20L;

    protected int scanRadius = DEFAULT_SCAN_RADIUS;
    protected int scanHeight = DEFAULT_SCAN_HEIGHT;
    protected int scanOffsetX = 0;
    protected int scanOffsetY = 0;
    protected int scanOffsetZ = 0;
    protected String sensorId = "";
    protected String buyTemplateId = "";
    protected String marketId = "";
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
        double centerY = this.worldPosition.getY() + 0.5D + this.scanOffsetY;
        double centerZ = this.worldPosition.getZ() + 0.5D + this.scanOffsetZ;
        double horizontalRadius = this.scanRadius;
        double minY = this.worldPosition.getY() + this.scanOffsetY;
        double maxY = minY + this.scanHeight;

        List<Ship> rawShips = VS.getShipsInBoxBroad(
            level,
            centerX - horizontalRadius, minY, centerZ - horizontalRadius,
            centerX + horizontalRadius, maxY, centerZ + horizontalRadius
        );
        ShipMetadataSavedData metadataStore = ShipMetadataSavedData.get(level);

        Map<Long, ScannedShip> deduped = new LinkedHashMap<>();
        for (Ship ship : rawShips) {
            if (ship == null || ship.getTransform() == null || ship.getTransform().getPosition() == null) {
                continue;
            }

            ShipMetadataSavedData.ShipMetadataEntry metadata = metadataStore == null ? null : metadataStore.get(ship.getId());
            ScannedShip scanned = ScannedShip.fromShip(ship, centerX, centerY, centerZ, metadata);
            if (scanned != null) {
                deduped.putIfAbsent(scanned.shipId(), scanned);
            }
        }

        List<ScannedShip> ordered = new ArrayList<>(deduped.values());
        ordered.sort(Comparator.comparingDouble(ScannedShip::distance).thenComparingLong(ScannedShip::shipId));

        this.shipCount = ordered.size();
        this.primaryShipId = ordered.isEmpty() ? -1L : ordered.get(0).shipId();
        this.lastScanGameTime = gameTime;
        this.candidates.clear();
        this.primaryData = new CompoundTag();

        for (int i = 0; i < ordered.size() && i < MAX_STORED_CANDIDATES; i++) {
            CompoundTag candidate = buildCandidateTag(ordered.get(i));
            this.candidates.add(candidate);
            if (i == 0) {
                this.primaryData = candidate.copy();
            }
        }
    }

    public void setScanRadius(int newRadius) {
        this.scanRadius = Math.max(MIN_SCAN_RADIUS, Math.min(MAX_SCAN_RADIUS, newRadius));
    }

    public void setScanHeight(int newHeight) {
        this.scanHeight = Math.max(MIN_SCAN_HEIGHT, Math.min(MAX_SCAN_HEIGHT, newHeight));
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
        if (normalized.length() > 64) {
            normalized = normalized.substring(0, 64);
        }
        this.sensorId = normalized;
    }

    public String getDeliveryPointId() {
        return this.sensorId;
    }

    public void setDeliveryPointId(String deliveryPointId) {
        setSensorId(deliveryPointId);
    }

    public String getBuyTemplateId() {
        return this.buyTemplateId;
    }

    public void setBuyTemplateId(String newBuyTemplateId) {
        if (newBuyTemplateId == null) {
            this.buyTemplateId = "";
            return;
        }

        String normalized = newBuyTemplateId.trim();
        if (normalized.length() > 128) {
            normalized = normalized.substring(0, 128);
        }
        this.buyTemplateId = normalized;
    }

    public String getMarketId() {
        return this.marketId;
    }

    public void setMarketId(String newMarketId) {
        if (newMarketId == null) {
            this.marketId = "";
            return;
        }

        String normalized = newMarketId.trim();
        if (normalized.length() > 64) {
            normalized = normalized.substring(0, 64);
        }
        this.marketId = normalized;
    }

    public void setScanParametersAndRescan(ServerLevel level, String newSensorId, String newBuyTemplateId, String newMarketId, int newRadius, int newHeight) {
        setSensorId(newSensorId);
        setBuyTemplateId(newBuyTemplateId);
        setMarketId(newMarketId);
        setScanRadius(newRadius);
        setScanHeight(newHeight);
        scanNearbyShips(level);
        markUpdated();
    }

    protected abstract CompoundTag buildCandidateTag(ScannedShip scanned);

    protected abstract Component getDisplayTitle();

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("SensorId", this.sensorId);
        tag.putString("BuyTemplateId", this.buyTemplateId);
        tag.putString("MarketId", this.marketId);
        tag.putInt("ScanRadius", this.scanRadius);
        tag.putInt("ScanHeight", this.scanHeight);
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
    public void load(CompoundTag tag) {
        super.load(tag);
        this.sensorId = tag.getString("SensorId");
        this.buyTemplateId = tag.getString("BuyTemplateId");
        this.marketId = tag.getString("MarketId");
        this.scanRadius = tag.contains("ScanRadius", Tag.TAG_INT) ? tag.getInt("ScanRadius") : DEFAULT_SCAN_RADIUS;
        this.scanHeight = tag.contains("ScanHeight", Tag.TAG_INT) ? tag.getInt("ScanHeight") : DEFAULT_SCAN_HEIGHT;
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
        return this.scanRadius;
    }

    public int getScanHeight() {
        return this.scanHeight;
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
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    protected record ScannedShip(
        Ship ship,
        long shipId,
        String slug,
        String rawSlug,
        String runtimeId,
        String ownerTeamId,
        String presetId,
        String cargoType,
        String missionId,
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
        static ScannedShip fromShip(Ship ship, double centerX, double centerY, double centerZ, ShipMetadataSavedData.ShipMetadataEntry metadata) {
            var transform = ship.getTransform();
            if (transform == null || transform.getPosition() == null) {
                return null;
            }

            var pos = transform.getPosition();
            var vel = ship.getVelocity();
            var angVel = ship.getAngularVelocity();
            var rot = transform.getRotation();

            double dx = pos.x() - centerX;
            double dy = pos.y() - centerY;
            double dz = pos.z() - centerZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

            String rawSlug = ship.getSlug() == null ? "" : ship.getSlug();
            String displayName = rawSlug;
            String runtimeId = "";
            String ownerTeamId = "";
            String presetId = "";
            String cargoType = "";
            String missionId = "";
            if (metadata != null) {
                if (metadata.customName() != null && !metadata.customName().isBlank()) {
                    displayName = metadata.customName();
                }
                runtimeId = metadata.runtimeId() == null ? "" : metadata.runtimeId();
                ownerTeamId = metadata.ownerTeamId() == null ? "" : metadata.ownerTeamId();
                presetId = metadata.presetId() == null ? "" : metadata.presetId();
                cargoType = metadata.cargoType() == null ? "" : metadata.cargoType();
                missionId = metadata.missionId() == null ? "" : metadata.missionId();
            }

            return new ScannedShip(
                ship,
                ship.getId(),
                displayName,
                rawSlug,
                runtimeId,
                ownerTeamId,
                presetId,
                cargoType,
                missionId,
                distance,
                pos.x(),
                pos.y(),
                pos.z(),
                vel == null ? 0.0D : vel.x(),
                vel == null ? 0.0D : vel.y(),
                vel == null ? 0.0D : vel.z(),
                angVel == null ? 0.0D : angVel.x(),
                angVel == null ? 0.0D : angVel.y(),
                angVel == null ? 0.0D : angVel.z(),
                rot == null ? 0.0D : rot.x(),
                rot == null ? 0.0D : rot.y(),
                rot == null ? 0.0D : rot.z(),
                rot == null ? 1.0D : rot.w()
            );
        }

    }

    private static int clampOffset(int value) {
        return Math.max(-64, Math.min(64, value));
    }
}
