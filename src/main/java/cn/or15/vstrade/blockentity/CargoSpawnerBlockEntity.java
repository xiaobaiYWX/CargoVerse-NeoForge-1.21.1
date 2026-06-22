package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import cn.or15.vstrade.trade.CargoTypePriceMultipliers;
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
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public class CargoSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String sellTypeMultipliersRaw = "";
    private String marketId = "";
    private String cargoDefinitionIdsRaw = "";
    private int displayCount = 3;
    private String weightsRaw = "";
    private int spawnOffsetX = 0;
    private int spawnOffsetY = 0;
    private int spawnOffsetZ = 0;
    private long lastSpawnedShipId = -1L;
    private String lastResult = "";

    public CargoSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BUY_TERMINAL.get(), pos, blockState);
    }

    public void setConfig(String sellTypeMultipliersRaw,
                          String marketId,
                          String cargoDefinitionIdsRaw,
                          int displayCount,
                          String weightsRaw,
                          int spawnOffsetX,
                          int spawnOffsetY,
                          int spawnOffsetZ) {
        this.sellTypeMultipliersRaw = CargoTypePriceMultipliers.normalize(sellTypeMultipliersRaw, 512);
        this.marketId = normalize(marketId, 64);
        this.cargoDefinitionIdsRaw = normalize(cargoDefinitionIdsRaw, 4096);
        this.displayCount = Math.max(1, Math.min(16, displayCount));
        this.weightsRaw = normalize(weightsRaw, 4096);
        this.spawnOffsetX = clampOffset(spawnOffsetX);
        this.spawnOffsetY = clampOffset(spawnOffsetY);
        this.spawnOffsetZ = clampOffset(spawnOffsetZ);
        markUpdated();
    }

    public void setConfig(String sellTypeMultipliersRaw,
                          String marketId,
                          String cargoDefinitionIdsRaw,
                          int displayCount,
                          String weightsRaw) {
        setConfig(sellTypeMultipliersRaw, marketId, cargoDefinitionIdsRaw, displayCount, weightsRaw, this.spawnOffsetX, this.spawnOffsetY, this.spawnOffsetZ);
    }

    public CargoDefinitionSpawner.SpawnResult trySpawnDefault(ServerLevel level) {
        if (getDefaultPresetId().isBlank()) {
            CargoDefinitionSpawner.SpawnResult result = CargoDefinitionSpawner.SpawnResult.failure("Default cargo definition id is empty");
            applyResult(result);
            return result;
        }

        CargoDefinitionSpawner.SpawnResult result = CargoDefinitionSpawner.spawn(
            level,
            getDefaultPresetId(),
            this.worldPosition,
            "",
            ""
        );
        applyResult(result);
        return result;
    }

    public CargoDefinitionSpawner.SpawnResult spawn(ServerLevel level,
                                               String presetId,
                                               String customName,
                                               String cargoType,
                                               String runtimeId,
                                               String ownerId,
                                               String affixIdsRaw,
                                               BlockPos extraOffset) {
        CargoDefinitionSpawner.SpawnResult result = CargoDefinitionSpawner.spawn(
            level,
            presetId == null || presetId.isBlank() ? getDefaultPresetId() : presetId,
            this.worldPosition,
            customName == null ? "" : customName,
            cargoType == null ? "" : cargoType,
            runtimeId == null ? "" : runtimeId,
            ownerId == null ? "" : ownerId,
            affixIdsRaw == null ? "" : affixIdsRaw,
            extraOffset
        );
        applyResult(result);
        return result;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("spawnerKey", pointKey());
        out.put("sellTypeMultipliersRaw", this.sellTypeMultipliersRaw);
        out.put("marketId", this.marketId);
        out.put("cargoDefinitionIdsRaw", this.cargoDefinitionIdsRaw);
        out.put("displayCount", this.displayCount);
        out.put("weightsRaw", this.weightsRaw);
        out.put("spawnOffsetX", this.spawnOffsetX);
        out.put("spawnOffsetY", this.spawnOffsetY);
        out.put("spawnOffsetZ", this.spawnOffsetZ);
        out.put("nodeRole", "spawn");
        out.put("x", this.worldPosition.getX());
        out.put("y", this.worldPosition.getY());
        out.put("z", this.worldPosition.getZ());
        out.put("lastSpawnedShipId", this.lastSpawnedShipId);
        out.put("lastResult", this.lastResult);
        return out;
    }

    public String getSellTypeMultipliersRaw() {
        return sellTypeMultipliersRaw;
    }

    public String getMarketId() {
        return marketId;
    }

    public String getCargoDefinitionIdsRaw() {
        return cargoDefinitionIdsRaw;
    }

    public int getDisplayCount() {
        return displayCount;
    }

    public String getWeightsRaw() {
        return weightsRaw;
    }

    public int getSpawnOffsetX() {
        return spawnOffsetX;
    }

    public int getSpawnOffsetY() {
        return spawnOffsetY;
    }

    public int getSpawnOffsetZ() {
        return spawnOffsetZ;
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public String getDefaultPresetId() {
        return "";
    }

    public long getLastSpawnedShipId() {
        return lastSpawnedShipId;
    }

    public String getLastResult() {
        return lastResult;
    }

    public void clearLastSpawnedData(String resultMessage) {
        this.lastSpawnedShipId = -1L;
        this.lastResult = normalize(resultMessage, 128);
        markUpdated();
    }

    private void applyResult(CargoDefinitionSpawner.SpawnResult result) {
        this.lastSpawnedShipId = result.shipId();
        this.lastResult = result.success() ? "ok" : result.message();
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("SellTypeMultipliersRaw", this.sellTypeMultipliersRaw);
        tag.putString("MarketId", this.marketId);
        tag.putString("CargoDefinitionIdsRaw", this.cargoDefinitionIdsRaw);
        tag.putInt("DisplayCount", this.displayCount);
        tag.putString("WeightsRaw", this.weightsRaw);
        tag.putInt("SpawnOffsetX", this.spawnOffsetX);
        tag.putInt("SpawnOffsetY", this.spawnOffsetY);
        tag.putInt("SpawnOffsetZ", this.spawnOffsetZ);
        tag.putLong("LastSpawnedShipId", this.lastSpawnedShipId);
        tag.putString("LastResult", this.lastResult);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.sellTypeMultipliersRaw = CargoTypePriceMultipliers.normalize(tag.getString("SellTypeMultipliersRaw"), 512);
        this.marketId = tag.getString("MarketId");
        this.cargoDefinitionIdsRaw = tag.getString("CargoDefinitionIdsRaw");
        this.displayCount = tag.contains("DisplayCount") ? Math.max(1, Math.min(16, tag.getInt("DisplayCount"))) : 3;
        this.weightsRaw = tag.getString("WeightsRaw");
        if (tag.contains("SpawnOffsetX")) {
            this.spawnOffsetX = clampOffset(tag.getInt("SpawnOffsetX"));
        } else {
            this.spawnOffsetX = 0;
        }
        if (tag.contains("SpawnOffsetY")) {
            this.spawnOffsetY = clampOffset(tag.getInt("SpawnOffsetY"));
        } else {
            this.spawnOffsetY = 0;
        }
        if (tag.contains("SpawnOffsetZ")) {
            this.spawnOffsetZ = clampOffset(tag.getInt("SpawnOffsetZ"));
        } else {
            this.spawnOffsetZ = 0;
        }
        this.lastSpawnedShipId = tag.getLong("LastSpawnedShipId");
        this.lastResult = tag.getString("LastResult");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.buy_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.sellTypeMultipliersRaw, this.marketId, this.cargoDefinitionIdsRaw, this.displayCount, this.weightsRaw, this.spawnOffsetX, this.spawnOffsetY, this.spawnOffsetZ, "S", Map.of(), Map.of());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private static String normalize(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }
    private static int clampOffset(int value) {
        return Math.max(-64, Math.min(64, value));
    }
}


