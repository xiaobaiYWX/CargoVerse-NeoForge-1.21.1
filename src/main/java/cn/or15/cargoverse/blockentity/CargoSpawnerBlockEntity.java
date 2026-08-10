package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.ship.CargoDefinitionSpawner;
import cn.or15.cargoverse.trade.CargoSaleDefinition;
import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import cn.or15.cargoverse.trade.TradePointSaleSlot;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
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
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
    private int spawnOffsetX = 0;
    private int spawnOffsetY = 1;
    private int spawnOffsetZ = 0;
    private long lastSpawnedShipId = -1L;
    private String lastResult = "";
    private static final String SALE_SLOT_SEPARATOR = "|";
    private final List<String> visibleCargoDefinitionIds = new ArrayList<>();
    private final Map<String, String> visibleCargoTypes = new LinkedHashMap<>();

    public CargoSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BUY_TERMINAL.get(), pos, blockState);
    }

    public void setTerminalConfig(String tradePointId,
                                  int spawnOffsetX,
                                  int spawnOffsetY,
                                  int spawnOffsetZ) {
        String normalizedTradePointId = TradePointIds.normalize(tradePointId);
        boolean bindingChanged = !normalizedTradePointId.equals(this.tradePointId);
        this.tradePointId = normalizedTradePointId;
        syncTradePointDefinitionCache();
        this.spawnOffsetX = clampOffset(spawnOffsetX);
        this.spawnOffsetY = clampOffset(spawnOffsetY);
        this.spawnOffsetZ = clampOffset(spawnOffsetZ);
        if (bindingChanged) {
            clearSaleRound();
            if (this.level instanceof ServerLevel) {
                ensureSaleRound();
            }
        }
        markUpdated();
    }

    public CargoDefinitionSpawner.SpawnResult spawn(ServerLevel level,
                                               String presetId,
                                               String customName,
                                               String cargoType,
                                               String runtimeId,
                                               String ownerId,
                                               String affixIdsRaw,
                                               BlockPos terminalOffset) {
        CargoDefinitionSpawner.SpawnResult result = CargoDefinitionSpawner.spawn(
            level,
            presetId == null ? "" : presetId,
            this.worldPosition,
            customName == null ? "" : customName,
            cargoType == null ? "" : cargoType,
            runtimeId == null ? "" : runtimeId,
            ownerId == null ? "" : ownerId,
            affixIdsRaw == null ? "" : affixIdsRaw,
            terminalOffset
        );
        applyResult(result);
        return result;
    }

    public String getTradePointId() {
        return tradePointId;
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || normalized.equals(this.tradePointId)) {
            return;
        }
        this.tradePointId = normalized;
        this.cachedTradePointDefinitionId = "";
        clearSaleRound();
        setChanged();
    }

    public String getCargoDefinitionIdsRaw() {
        if (!hasBoundTradePoint()) {
            return "";
        }
        CargoSaleDefinition definition = terminalDefinition();
        if (definition == null) {
            return "";
        }
        double prosperity = currentProsperity();
        return definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .filter(entry -> hasAvailableOutputType(entry.cargoDefinitionId()))
            .map(CargoSaleDefinition.CargoEntry::cargoDefinitionId)
            .distinct()
            .collect(java.util.stream.Collectors.joining(", "));
    }

    public int getDisplayCount() {
        if (!hasBoundTradePoint()) {
            return 0;
        }
        CargoSaleDefinition definition = terminalDefinition();
        if (definition != null) {
            return TradePointEconomyHelper.maximumListCount((ServerLevel) this.level, effectiveTradePointId());
        }
        return 0;
    }

    public String getWeightsRaw() {
        if (!hasBoundTradePoint()) {
            return "";
        }
        CargoSaleDefinition definition = terminalDefinition();
        if (definition != null) {
            double prosperity = currentProsperity();
            return definition.cargo().stream()
                .filter(entry -> prosperity >= entry.requiredProsperity())
                .map(entry -> entry.cargoDefinitionId() + "=" + entry.weight())
                .collect(java.util.stream.Collectors.joining(", "));
        }
        return "";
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

    public List<String> currentDisplayedCargoDefinitionIds() {
        ensureSaleRound();
        return List.copyOf(this.visibleCargoDefinitionIds);
    }

    public String displayedCargoDefinitionId(String saleSlotKey) {
        return definitionIdFromSaleSlot(saleSlotKey);
    }

    public static String saleSlotKey(String cargoDefinitionId, String cargoType) {
        String definitionId = normalize(cargoDefinitionId, 256);
        return definitionId.isBlank() ? "" : definitionId + SALE_SLOT_SEPARATOR + CargoType.normalize(cargoType);
    }

    public static String definitionIdFromSaleSlot(String saleSlotKey) {
        String key = normalize(saleSlotKey, 320);
        int separator = key.lastIndexOf(SALE_SLOT_SEPARATOR);
        return separator < 0 ? key : normalize(key.substring(0, separator), 256);
    }

    public static String cargoTypeFromSaleSlot(String saleSlotKey) {
        String key = normalize(saleSlotKey, 320);
        int separator = key.lastIndexOf(SALE_SLOT_SEPARATOR);
        return separator < 0 ? CargoType.NONE.id() : CargoType.normalize(key.substring(separator + 1));
    }

    public int remainingStock(String saleSlotKey) {
        ensureSaleRound();
        return availableCargoCount(saleSlotKey);
    }

    public String displayedCargoType(String saleSlotKey) {
        ensureSaleRound();
        String key = normalize(saleSlotKey, 320);
        return this.visibleCargoTypes.getOrDefault(key, cargoTypeFromSaleSlot(key));
    }

    public Map<String, String> currentDisplayedCargoTypes() {
        ensureSaleRound();
        return Map.copyOf(this.visibleCargoTypes);
    }

    public Map<String, Integer> currentRequiredProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) return Map.of();
        Map<String, Integer> out = new LinkedHashMap<>();
        for (TradePointSaleSlot slot : TradePointEconomyHelper.saleSlots(serverLevel, effectiveTradePointId())) {
            out.put(saleSlotKey(slot.cargoDefinitionId(), slot.cargoType()), slot.requiredProsperity());
        }
        return Map.copyOf(out);
    }

    public int requiredProsperity(String saleSlotKey) {
        return currentRequiredProsperity().getOrDefault(normalize(saleSlotKey, 320), 0);
    }

    public int prosperityLevel() { return (int) currentProsperity(); }

    public List<String> sellableCargoTypes() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return List.of();
        }
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        double prosperity = currentProsperity();
        return tradePoint.outputResources().entrySet().stream()
            .filter(entry -> prosperity >= entry.getValue().requiredProsperity())
            .map(Map.Entry::getKey)
            .toList();
    }

    public int displayRemainingStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        if (!this.visibleCargoDefinitionIds.contains(id)) {
            return 0;
        }
        return availableCargoCount(id);
    }

    public boolean hasStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        return this.visibleCargoDefinitionIds.contains(id) && availableCargoCount(id) > 0;
    }

    public boolean consumeStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        if (!this.visibleCargoDefinitionIds.contains(id) || !(this.level instanceof ServerLevel serverLevel)) return false;
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(definitionIdFromSaleSlot(id));
        if (definition == null) return false;
        String cargoType = this.visibleCargoTypes.getOrDefault(id, cargoTypeFromSaleSlot(id));
        int cargoUnits = definition.cargoUnits(cargoType);
        if (cargoUnits <= 0) return false;
        return TradePointInventoryService.consumeOutputUnits(
            serverLevel,
            effectiveTradePointId(),
            cargoType,
            cargoUnits
        );
    }

    private int availableCargoCount(String saleSlotKey) {
        String id = normalize(saleSlotKey, 320);
        if (!this.visibleCargoDefinitionIds.contains(id) || !(this.level instanceof ServerLevel serverLevel)) return 0;
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(definitionIdFromSaleSlot(id));
        if (definition == null) return 0;
        String cargoType = this.visibleCargoTypes.getOrDefault(id, cargoTypeFromSaleSlot(id));
        int cargoUnits = definition.cargoUnits(cargoType);
        if (cargoUnits <= 0) return 0;
        double units = TradePointInventoryService.outputUnits(serverLevel, effectiveTradePointId(), cargoType);
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(units / cargoUnits));
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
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
        tag.putString("TradePointId", this.tradePointId);
        syncTradePointDefinitionCache();
        tag.putString("CachedTradePointDefinitionId", this.cachedTradePointDefinitionId);
        tag.putInt("SpawnOffsetX", this.spawnOffsetX);
        tag.putInt("SpawnOffsetY", this.spawnOffsetY);
        tag.putInt("SpawnOffsetZ", this.spawnOffsetZ);
        tag.putLong("LastSpawnedShipId", this.lastSpawnedShipId);
        tag.putString("LastResult", this.lastResult);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
        this.spawnOffsetX = tag.contains("SpawnOffsetX") ? clampOffset(tag.getInt("SpawnOffsetX")) : 0;
        this.spawnOffsetY = tag.contains("SpawnOffsetY") ? clampOffset(tag.getInt("SpawnOffsetY")) : 1;
        this.spawnOffsetZ = tag.contains("SpawnOffsetZ") ? clampOffset(tag.getInt("SpawnOffsetZ")) : 0;
        this.lastSpawnedShipId = tag.getLong("LastSpawnedShipId");
        this.lastResult = tag.getString("LastResult");
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoTypes.clear();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.buy_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.tradePointId, getCargoDefinitionIdsRaw(), currentDisplayedCargoDefinitionIds(), getDisplayCount(), getWeightsRaw(), getSpawnOffsetX(), getSpawnOffsetY(), getSpawnOffsetZ(), "S", (int) currentProsperity(), Map.of(), Map.of(), Map.of(), currentRequiredProsperity(), Map.of(), Map.of(), sellableCargoTypes(), false);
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

    private CargoSaleDefinition terminalDefinition() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) return null;
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        return new CargoSaleDefinition(tradePoint.id(), tradePoint.saleCargo());
    }

    private boolean hasAvailableOutputType(String cargoDefinitionId) {
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        if (cargo == null) return false;
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        double prosperity = currentProsperity();
        return cargo.cargoTypes().keySet().stream().anyMatch(type -> {
            TradePointDefinition.ResourceDefinition resource = tradePoint.outputResource(type);
            return resource != null && prosperity >= resource.requiredProsperity();
        });
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!hasBoundTradePoint()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointProgressionService.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private void ensureSaleRound() {
        if (!hasBoundTradePoint()) {
            clearSaleRound();
            return;
        }
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        List<TradePointSaleSlot> sharedSlots = TradePointEconomyHelper.saleSlots(serverLevel, effectiveTradePointId());
        List<String> sharedKeys = sharedSlots.stream().map(slot -> saleSlotKey(slot.cargoDefinitionId(), slot.cargoType())).toList();
        Map<String, String> sharedTypes = new LinkedHashMap<>();
        sharedSlots.forEach(slot -> sharedTypes.put(saleSlotKey(slot.cargoDefinitionId(), slot.cargoType()), slot.cargoType()));
        if (!this.visibleCargoDefinitionIds.equals(sharedKeys) || !this.visibleCargoTypes.equals(sharedTypes)) {
            this.visibleCargoDefinitionIds.clear();
            this.visibleCargoDefinitionIds.addAll(sharedKeys);
            this.visibleCargoTypes.clear();
            this.visibleCargoTypes.putAll(sharedTypes);
            setChanged();
        }
    }

    private String effectiveTradePointId() {
        return this.tradePointId;
    }

    private boolean hasBoundTradePoint() {
        if (this.tradePointId.isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointEconomyHelper.isTradePointActive(serverLevel, effectiveTradePointId());
    }

    private void syncTradePointDefinitionCache() {
        if (this.level instanceof ServerLevel serverLevel) {
            syncTradePointDefinitionCache(serverLevel);
        }
    }

    private void syncTradePointDefinitionCache(ServerLevel serverLevel) {
        if (this.tradePointId.isBlank()) {
            return;
        }
        String resolved = TradePointEconomyHelper.registeredDefinitionId(serverLevel, effectiveTradePointId());
        if (!resolved.equals(this.cachedTradePointDefinitionId)) {
            this.cachedTradePointDefinitionId = resolved;
            setChanged();
        }
    }

    private void clearSaleRound() {
        if (this.visibleCargoDefinitionIds.isEmpty()) {
            return;
        }
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoTypes.clear();
        setChanged();
    }
}


