package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import cn.or15.vstrade.trade.CargoSaleDefinition;
import cn.or15.vstrade.trade.CargoSaleDefinitionReloadListener;
import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.trade.TradePointDefinition;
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
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
    private String terminalDefinitionId = "";
    private int spawnOffsetX = 0;
    private int spawnOffsetY = 1;
    private int spawnOffsetZ = 0;
    private long lastSpawnedShipId = -1L;
    private String lastResult = "";
    private String stockedDefinitionId = "";
    private int stockedDefinitionSignature = 0;
    private int stockedUnlockSignature = 0;
    private long nextListRefreshGameTime = 0L;
    private long nextRestockGameTime = 0L;
    private final List<String> visibleCargoDefinitionIds = new ArrayList<>();
    private final Map<String, Integer> visibleCargoStock = new LinkedHashMap<>();

    public CargoSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BUY_TERMINAL.get(), pos, blockState);
    }

    public void setTerminalConfig(String terminalDefinitionId,
                                  String tradePointId,
                                  int spawnOffsetX,
                                  int spawnOffsetY,
                                  int spawnOffsetZ) {
        String normalizedDefinitionId = normalize(terminalDefinitionId, 256);
        String normalizedTradePointId = normalizeTradePointId(tradePointId);
        boolean bindingChanged = !normalizedDefinitionId.equals(this.terminalDefinitionId)
            || !normalizedTradePointId.equals(this.tradePointId);
        this.terminalDefinitionId = normalizedDefinitionId;
        this.tradePointId = normalizedTradePointId;
        syncTradePointDefinitionCache();
        this.spawnOffsetX = clampOffset(spawnOffsetX);
        this.spawnOffsetY = clampOffset(spawnOffsetY);
        this.spawnOffsetZ = clampOffset(spawnOffsetZ);
        if (bindingChanged) {
            clearSaleRound();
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

    public String getTerminalDefinitionId() {
        return this.terminalDefinitionId;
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
            return resolvedBaseDisplayCount() + resolvedDisplayCountBonus(definition);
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

    public int remainingStock(String cargoDefinitionId) {
        ensureSaleRound();
        return Math.max(0, this.visibleCargoStock.getOrDefault(normalize(cargoDefinitionId, 256), 0));
    }

    public int displayRemainingStock(String cargoDefinitionId) {
        ensureSaleRound();
        String id = normalize(cargoDefinitionId, 256);
        if (!this.visibleCargoDefinitionIds.contains(id)) {
            return 0;
        }
        Integer stock = this.visibleCargoStock.get(id);
        return stock == null ? -1 : Math.max(0, stock);
    }

    public boolean hasStock(String cargoDefinitionId) {
        ensureSaleRound();
        String id = normalize(cargoDefinitionId, 256);
        return this.visibleCargoDefinitionIds.contains(id)
            && (!this.visibleCargoStock.containsKey(id) || this.visibleCargoStock.get(id) > 0);
    }

    public boolean consumeStock(String cargoDefinitionId) {
        ensureSaleRound();
        String id = normalize(cargoDefinitionId, 256);
        Integer stock = this.visibleCargoStock.get(id);
        if (stock == null) {
            return this.visibleCargoDefinitionIds.contains(id);
        }
        if (stock <= 0) {
            return false;
        }
        this.visibleCargoStock.put(id, stock - 1);
        markUpdated();
        return true;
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
        tag.putString("TerminalDefinitionId", this.terminalDefinitionId);
        tag.putInt("SpawnOffsetX", this.spawnOffsetX);
        tag.putInt("SpawnOffsetY", this.spawnOffsetY);
        tag.putInt("SpawnOffsetZ", this.spawnOffsetZ);
        tag.putLong("LastSpawnedShipId", this.lastSpawnedShipId);
        tag.putString("LastResult", this.lastResult);
        tag.putString("StockedDefinitionId", this.stockedDefinitionId);
        tag.putInt("StockedDefinitionSignature", this.stockedDefinitionSignature);
        tag.putInt("StockedUnlockSignature", this.stockedUnlockSignature);
        tag.putLong("NextListRefreshGameTime", this.nextListRefreshGameTime);
        tag.putLong("NextRestockGameTime", this.nextRestockGameTime);
        ListTag saleRound = new ListTag();
        for (String id : this.visibleCargoDefinitionIds) {
            CompoundTag row = new CompoundTag();
            row.putString("CargoDefinitionId", id);
            if (this.visibleCargoStock.containsKey(id)) {
                row.putInt("Stock", Math.max(0, this.visibleCargoStock.get(id)));
            }
            saleRound.add(row);
        }
        tag.put("SaleRound", saleRound);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = normalizeTradePointId(tag.getString("TradePointId"));
        this.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
        this.terminalDefinitionId = normalize(tag.getString("TerminalDefinitionId"), 256);
        this.spawnOffsetX = tag.contains("SpawnOffsetX") ? clampOffset(tag.getInt("SpawnOffsetX")) : 0;
        this.spawnOffsetY = tag.contains("SpawnOffsetY") ? clampOffset(tag.getInt("SpawnOffsetY")) : 1;
        this.spawnOffsetZ = tag.contains("SpawnOffsetZ") ? clampOffset(tag.getInt("SpawnOffsetZ")) : 0;
        this.lastSpawnedShipId = tag.getLong("LastSpawnedShipId");
        this.lastResult = tag.getString("LastResult");
        this.stockedDefinitionId = normalize(tag.getString("StockedDefinitionId"), 256);
        this.stockedDefinitionSignature = tag.getInt("StockedDefinitionSignature");
        this.stockedUnlockSignature = tag.getInt("StockedUnlockSignature");
        this.nextListRefreshGameTime = tag.getLong("NextListRefreshGameTime");
        this.nextRestockGameTime = tag.getLong("NextRestockGameTime");
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoStock.clear();
        for (Tag element : tag.getList("SaleRound", Tag.TAG_COMPOUND)) {
            if (element instanceof CompoundTag row) {
                String id = normalize(row.getString("CargoDefinitionId"), 256);
                if (!id.isBlank()) {
                    this.visibleCargoDefinitionIds.add(id);
                    if (row.contains("Stock", Tag.TAG_INT)) {
                        this.visibleCargoStock.put(id, Math.max(0, row.getInt("Stock")));
                    }
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.buy_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.tradePointId, this.terminalDefinitionId, getCargoDefinitionIdsRaw(), getDisplayCount(), getWeightsRaw(), getSpawnOffsetX(), getSpawnOffsetY(), getSpawnOffsetZ(), "S", Map.of(), Map.of(), Map.of(), false);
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

    private static String normalizeTradePointId(String value) {
        String normalized = normalize(value, 64);
        String oldGeneratedPrefix = "cargoverse:trade_point/";
        if (normalized.startsWith(oldGeneratedPrefix)) {
            return normalize(normalized.substring(oldGeneratedPrefix.length()), 64);
        }
        return normalized;
    }

    private static int clampOffset(int value) {
        return Math.max(-64, Math.min(64, value));
    }

    private CargoSaleDefinition terminalDefinition() {
        return CargoSaleDefinitionReloadListener.INSTANCE.get(this.terminalDefinitionId);
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!hasBoundTradePoint()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointEconomyHelper.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private void ensureSaleRound() {
        if (!hasBoundTradePoint()) {
            clearSaleRound();
            return;
        }
        CargoSaleDefinition definition = terminalDefinition();
        if (definition == null) {
            clearSaleRound();
            return;
        }
        long now = this.level == null ? 0L : this.level.getGameTime();
        double prosperity = currentProsperity();
        int definitionSignature = definitionSignature(definition);
        int unlockSignature = unlockSignature(definition, prosperity);
        if (definition.id().toString().equals(this.stockedDefinitionId)
            && definitionSignature == this.stockedDefinitionSignature
            && unlockSignature == this.stockedUnlockSignature
            && !this.visibleCargoDefinitionIds.isEmpty()
            && visibleCargoStillValid(definition, prosperity)) {
            if (now >= this.nextListRefreshGameTime) {
                refreshSaleRound(definition, now, prosperity, definitionSignature, unlockSignature);
            } else if (now >= this.nextRestockGameTime) {
                restockSaleRound(definition, now);
            }
            return;
        }

        refreshSaleRound(definition, now, prosperity, definitionSignature, unlockSignature);
    }

    private boolean visibleCargoStillValid(CargoSaleDefinition definition, double prosperity) {
        List<String> eligible = definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .map(CargoSaleDefinition.CargoEntry::cargoDefinitionId)
            .distinct()
            .toList();
        return eligible.containsAll(this.visibleCargoDefinitionIds);
    }

    private void refreshSaleRound(CargoSaleDefinition definition, long now, double prosperity, int definitionSignature, int unlockSignature) {
        List<String> eligible = definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .map(CargoSaleDefinition.CargoEntry::cargoDefinitionId)
            .distinct()
            .toList();
        long refreshIndex = now / Math.max(1L, resolvedListRefreshTime());
        List<String> displayed = CargoDefinitionSelection.pickDailyDisplayedCargoDefinitionIds(this, eligible, refreshIndex);
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoDefinitionIds.addAll(displayed);
        restockVisibleCargo(definition);
        this.stockedDefinitionId = definition.id().toString();
        this.stockedDefinitionSignature = definitionSignature;
        this.stockedUnlockSignature = unlockSignature;
        this.nextListRefreshGameTime = now + resolvedListRefreshTime();
        this.nextRestockGameTime = now + resolvedRestockTime(definition);
        setChanged();
    }

    private void restockSaleRound(CargoSaleDefinition definition, long now) {
        restockVisibleCargo(definition);
        this.nextRestockGameTime = now + resolvedRestockTime(definition);
        setChanged();
    }

    private void restockVisibleCargo(CargoSaleDefinition definition) {
        this.visibleCargoStock.clear();
        for (String id : this.visibleCargoDefinitionIds) {
            CargoSaleDefinition.CargoEntry entry = definition.cargo().stream()
                .filter(row -> row.cargoDefinitionId().equals(id))
                .findFirst()
                .orElse(null);
            if (entry != null && entry.stock() > 0) {
                this.visibleCargoStock.put(id, resolvedStock(id, entry.stock()));
            }
        }
    }

    private int definitionSignature(CargoSaleDefinition definition) {
        int hash = 31 * Long.hashCode(resolvedListRefreshTime()) + resolvedBaseRestockTime();
        hash = 31 * hash + resolvedBaseDisplayCount();
        for (CargoSaleDefinition.CargoEntry entry : definition.cargo()) {
            hash = 31 * hash + entry.hashCode();
        }
        return hash;
    }

    private int unlockSignature(CargoSaleDefinition definition, double prosperity) {
        int hash = 1;
        for (CargoSaleDefinition.CargoEntry entry : definition.cargo()) {
            hash = 31 * hash + (prosperity >= entry.requiredProsperity() ? 1 : 0);
        }
        return hash;
    }

    private int resolvedStock(String cargoDefinitionId, int baseStock) {
        int safeStock = Math.max(0, baseStock);
        if (safeStock <= 0 || !(this.level instanceof ServerLevel serverLevel)) {
            return safeStock;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1, (int) Math.round(safeStock * TradePointEconomyHelper.cargoStockModifier(serverLevel, effectiveTradePointId(), cargoDefinitionId)));
    }

    private long resolvedRestockTime(CargoSaleDefinition definition) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return resolvedBaseRestockTime();
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1L, Math.round(resolvedBaseRestockTime() * TradePointEconomyHelper.shopRefreshModifier(serverLevel, effectiveTradePointId())));
    }

    private int resolvedDisplayCountBonus(CargoSaleDefinition definition) {
        if (!(this.level instanceof ServerLevel serverLevel) || definition == null) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        double prosperity = currentProsperity();
        List<String> cargoTypes = definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .map(entry -> {
                CargoDefinition cargoDefinition = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
                return cargoDefinition == null ? CargoType.NONE.id() : cargoDefinition.cargoType();
            })
            .toList();
        return TradePointEconomyHelper.displayCountBonus(serverLevel, effectiveTradePointId(), cargoTypes);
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

    private long resolvedListRefreshTime() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return TradePointDefinition.DEFAULT_TICKS_PER_DAY;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1L, TradePointEconomyHelper.listRefreshTime(serverLevel, effectiveTradePointId()));
    }

    private int resolvedBaseRestockTime() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return TradePointDefinition.DEFAULT_INITIAL_RESTOCK_TIME;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1, TradePointEconomyHelper.initialRestockTime(serverLevel, effectiveTradePointId()));
    }

    private int resolvedBaseDisplayCount() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(0, TradePointEconomyHelper.initialListCount(serverLevel, effectiveTradePointId()));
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
        String resolved = TradePointEconomyHelper.ensureDefinitionRegistered(serverLevel, effectiveTradePointId(), this.cachedTradePointDefinitionId);
        if (!resolved.equals(this.cachedTradePointDefinitionId)) {
            this.cachedTradePointDefinitionId = resolved;
            setChanged();
        }
    }

    private void clearSaleRound() {
        if (this.stockedDefinitionId.isBlank() && this.visibleCargoDefinitionIds.isEmpty()) {
            return;
        }
        this.stockedDefinitionId = "";
        this.stockedDefinitionSignature = 0;
        this.stockedUnlockSignature = 0;
        this.nextListRefreshGameTime = 0L;
        this.nextRestockGameTime = 0L;
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoStock.clear();
        setChanged();
    }
}


