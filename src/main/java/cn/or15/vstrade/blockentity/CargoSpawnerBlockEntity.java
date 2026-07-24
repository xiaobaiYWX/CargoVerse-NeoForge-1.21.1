package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import cn.or15.vstrade.trade.CargoSaleDefinition;
import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.trade.TradePointDefinition;
import cn.or15.vstrade.trade.TradePointDefinitionReloadListener;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import cn.or15.vstrade.trade.TradePointIds;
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
import java.util.Random;

public class CargoSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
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
    private long observedDataRevision = Long.MIN_VALUE;
    private static final String SALE_SLOT_SEPARATOR = "|";
    private final List<String> visibleCargoDefinitionIds = new ArrayList<>();
    private final Map<String, Integer> visibleCargoStock = new LinkedHashMap<>();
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
        return Math.max(0, this.visibleCargoStock.getOrDefault(normalize(saleSlotKey, 320), 0));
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
        Integer stock = this.visibleCargoStock.get(id);
        return stock == null ? -1 : Math.max(0, stock);
    }

    public boolean hasStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        return this.visibleCargoDefinitionIds.contains(id)
            && (!this.visibleCargoStock.containsKey(id) || this.visibleCargoStock.get(id) > 0);
    }

    public boolean consumeStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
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
            row.putString("SaleSlotKey", id);
            row.putString("CargoDefinitionId", definitionIdFromSaleSlot(id));
            row.putString("CargoType", this.visibleCargoTypes.getOrDefault(id, CargoType.NONE.id()));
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
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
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
        this.visibleCargoTypes.clear();
        for (Tag element : tag.getList("SaleRound", Tag.TAG_COMPOUND)) {
            if (element instanceof CompoundTag row) {
                String cargoDefinitionId = normalize(row.getString("CargoDefinitionId"), 256);
                String cargoType = CargoType.normalize(row.getString("CargoType"));
                String id = saleSlotKey(cargoDefinitionId, cargoType);
                if (!id.isBlank()) {
                    this.visibleCargoDefinitionIds.add(id);
                    this.visibleCargoTypes.put(id, cargoType);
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
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.tradePointId, getCargoDefinitionIdsRaw(), currentDisplayedCargoDefinitionIds(), getDisplayCount(), getWeightsRaw(), getSpawnOffsetX(), getSpawnOffsetY(), getSpawnOffsetZ(), "S", Map.of(), Map.of(), Map.of(), Map.of(), sellableCargoTypes(), false);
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
            TradePointDefinition.CargoTypeSensitivity resource = tradePoint.outputResources().get(type);
            return resource != null && prosperity >= resource.requiredProsperity();
        });
    }

    private String pickOutputCargoType(String cargoDefinitionId, Random random) {
        if (!(this.level instanceof ServerLevel serverLevel)) return CargoType.NONE.id();
        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        if (cargo == null) return CargoType.NONE.id();
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        double prosperity = currentProsperity();
        List<Map.Entry<String, CargoDefinition.CargoTypeVariant>> candidates = cargo.cargoTypes().entrySet().stream()
            .filter(entry -> {
                TradePointDefinition.CargoTypeSensitivity resource = tradePoint.outputResources().get(entry.getKey());
                return resource != null && prosperity >= resource.requiredProsperity();
            })
            .toList();
        if (candidates.isEmpty()) return CargoType.NONE.id();
        int total = candidates.stream().mapToInt(entry -> entry.getValue().weight()).sum();
        int roll = random.nextInt(Math.max(1, total));
        for (Map.Entry<String, CargoDefinition.CargoTypeVariant> candidate : candidates) {
            roll -= candidate.getValue().weight();
            if (roll < 0) return candidate.getKey();
        }
        return candidates.get(candidates.size() - 1).getKey();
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
        long dataRevision = 31L * CargoDefinitionReloadListener.INSTANCE.revision()
            + TradePointDefinitionReloadListener.INSTANCE.revision();
        if (this.observedDataRevision != dataRevision) {
            this.visibleCargoDefinitionIds.clear();
            this.visibleCargoStock.clear();
            this.visibleCargoTypes.clear();
            this.stockedDefinitionId = "";
            this.stockedDefinitionSignature = 0;
            this.stockedUnlockSignature = 0;
            this.nextListRefreshGameTime = 0L;
            this.nextRestockGameTime = 0L;
            this.observedDataRevision = dataRevision;
        }
        long now = this.level == null ? 0L : this.level.getGameTime();
        double prosperity = currentProsperity();
        int definitionSignature = definitionSignature(definition);
        int unlockSignature = unlockSignature(definition, prosperity);
        if (definition.id().toString().equals(this.stockedDefinitionId)
            && definitionSignature == this.stockedDefinitionSignature
            && visibleCargoStillValid(definition, prosperity)) {
            if (unlockSignature != this.stockedUnlockSignature || now >= this.nextListRefreshGameTime) {
                settleSaleDay(definition, now, prosperity, definitionSignature, unlockSignature, now >= this.nextListRefreshGameTime);
            }
            return;
        }

        refreshSaleRound(definition, now, prosperity, definitionSignature, unlockSignature);
    }

    private boolean visibleCargoStillValid(CargoSaleDefinition definition, double prosperity) {
        List<String> eligible = definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .filter(entry -> hasAvailableOutputType(entry.cargoDefinitionId()))
            .map(CargoSaleDefinition.CargoEntry::cargoDefinitionId)
            .distinct()
            .toList();
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        for (String saleSlotKey : this.visibleCargoDefinitionIds) {
            String definitionId = definitionIdFromSaleSlot(saleSlotKey);
            if (!eligible.contains(definitionId)) return false;
            String selectedType = this.visibleCargoTypes.get(saleSlotKey);
            CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(definitionId);
            if (selectedType == null
                || cargo == null
                || !cargo.cargoTypes().containsKey(selectedType)
                || !tradePoint.outputResources().containsKey(selectedType)) {
                return false;
            }
        }
        return true;
    }

    private void refreshSaleRound(CargoSaleDefinition definition, long now, double prosperity, int definitionSignature, int unlockSignature) {
        this.visibleCargoDefinitionIds.clear();
        this.visibleCargoStock.clear();
        this.visibleCargoTypes.clear();
        settleSaleDay(definition, now, prosperity, definitionSignature, unlockSignature, true);
    }

    private void settleSaleDay(CargoSaleDefinition definition, long now, double prosperity, int definitionSignature, int unlockSignature, boolean restockExisting) {
        Map<String, CargoSaleDefinition.CargoEntry> entries = definition.cargo().stream()
            .collect(java.util.stream.Collectors.toMap(CargoSaleDefinition.CargoEntry::cargoDefinitionId, entry -> entry, (a, b) -> a, LinkedHashMap::new));
        this.visibleCargoDefinitionIds.removeIf(id -> {
            CargoSaleDefinition.CargoEntry entry = entries.get(definitionIdFromSaleSlot(id));
            return entry == null;
        });
        this.visibleCargoStock.keySet().retainAll(this.visibleCargoDefinitionIds);
        this.visibleCargoTypes.keySet().retainAll(this.visibleCargoDefinitionIds);

        List<CargoSaleDefinition.CargoEntry> eligible = definition.cargo().stream()
            .filter(entry -> prosperity >= entry.requiredProsperity())
            .filter(entry -> hasAvailableOutputType(entry.cargoDefinitionId()))
            .toList();
        long dayIndex = now / Math.max(1L, resolvedListRefreshTime());
        Random random = new Random(this.worldPosition.asLong() ^ dayIndex * 0x9E3779B97F4A7C15L);

        for (CargoSaleDefinition.CargoEntry entry : eligible) {
            if (!entry.alwaysAvailable()) continue;
            String cargoType = pickOutputCargoType(entry.cargoDefinitionId(), random);
            String slotKey = saleSlotKey(entry.cargoDefinitionId(), cargoType);
            if (!this.visibleCargoDefinitionIds.contains(slotKey)) {
                this.visibleCargoDefinitionIds.add(slotKey);
                this.visibleCargoTypes.put(slotKey, cargoType);
            }
            this.visibleCargoStock.remove(slotKey);
        }

        if (restockExisting) {
            for (String id : List.copyOf(this.visibleCargoDefinitionIds)) {
                CargoSaleDefinition.CargoEntry entry = entries.get(definitionIdFromSaleSlot(id));
                if (entry == null || entry.alwaysAvailable()) continue;
                addRestock(entry, id);
            }
        }

        int occupied = (int) this.visibleCargoDefinitionIds.stream()
            .filter(id -> {
                CargoSaleDefinition.CargoEntry entry = entries.get(definitionIdFromSaleSlot(id));
                return entry != null && !entry.alwaysAvailable();
            }).count();
        int target = resolvedBaseDisplayCount();
        List<CargoSaleDefinition.CargoEntry> pool = eligible.stream()
            .filter(entry -> !entry.alwaysAvailable())
            .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        List<String> orderedOutputTypes = unlockedOutputTypes(prosperity);
        boolean addedInRound = true;
        while (occupied < target && !pool.isEmpty() && !orderedOutputTypes.isEmpty() && addedInRound) {
            addedInRound = false;
            for (String cargoType : orderedOutputTypes) {
                if (occupied >= target) break;
                List<CargoSaleDefinition.CargoEntry> candidates = pool.stream()
                    .filter(entry -> supportsCargoType(entry.cargoDefinitionId(), cargoType))
                    .filter(entry -> !this.visibleCargoDefinitionIds.contains(saleSlotKey(entry.cargoDefinitionId(), cargoType)))
                    .toList();
                if (candidates.isEmpty()) continue;
                CargoSaleDefinition.CargoEntry picked = weightedPick(candidates, random);
                String id = saleSlotKey(picked.cargoDefinitionId(), cargoType);
                this.visibleCargoTypes.put(id, cargoType);
                int added = restockAmount(picked, id, picked.stockMax());
                this.visibleCargoDefinitionIds.add(id);
                this.visibleCargoStock.put(id, Math.min(picked.stockMax(), added));
                occupied++;
                addedInRound = true;
            }
        }
        this.stockedDefinitionId = definition.id().toString();
        this.stockedDefinitionSignature = definitionSignature;
        this.stockedUnlockSignature = unlockSignature;
        if (restockExisting || this.nextListRefreshGameTime <= 0L) {
            this.nextListRefreshGameTime = now + resolvedListRefreshTime();
        }
        this.nextRestockGameTime = this.nextListRefreshGameTime;
        setChanged();
    }

    private List<String> unlockedOutputTypes(double prosperity) {
        if (!(this.level instanceof ServerLevel serverLevel)) return List.of();
        return TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId()).outputResources().entrySet().stream()
            .filter(entry -> prosperity >= entry.getValue().requiredProsperity())
            .map(Map.Entry::getKey)
            .toList();
    }

    private static boolean supportsCargoType(String cargoDefinitionId, String cargoType) {
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        return definition != null && definition.cargoTypes().containsKey(cargoType);
    }

    private static CargoSaleDefinition.CargoEntry weightedPick(List<CargoSaleDefinition.CargoEntry> candidates, Random random) {
        long totalWeight = candidates.stream().mapToLong(CargoSaleDefinition.CargoEntry::weight).sum();
        long roll = random.nextLong(Math.max(1L, totalWeight));
        for (CargoSaleDefinition.CargoEntry candidate : candidates) {
            roll -= candidate.weight();
            if (roll < 0L) return candidate;
        }
        return candidates.get(candidates.size() - 1);
    }

    private void addRestock(CargoSaleDefinition.CargoEntry entry, String id) {
        int current = this.visibleCargoStock.getOrDefault(id, 0);
        int added = restockAmount(entry, id, entry.stockMax() - current);
        this.visibleCargoStock.put(id, Math.min(entry.stockMax(), current + added));
    }

    private int restockAmount(CargoSaleDefinition.CargoEntry entry, String id, int maxCargoCount) {
        String cargoType = this.visibleCargoTypes.getOrDefault(id, CargoType.NONE.id());
        CargoDefinition cargoDefinition = CargoDefinitionReloadListener.INSTANCE.get(definitionIdFromSaleSlot(id));
        int cargoUnits = cargoDefinition == null ? 0 : cargoDefinition.cargoUnits();
        return this.level instanceof ServerLevel serverLevel
            ? TradePointEconomyHelper.restockCargo(serverLevel, effectiveTradePointId(), cargoType, cargoUnits, maxCargoCount)
            : 0;
    }

    private int definitionSignature(CargoSaleDefinition definition) {
        int hash = 31 * Long.hashCode(resolvedListRefreshTime()) + resolvedBaseRestockTime();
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
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
            for (TradePointDefinition.CargoTypeSensitivity resource : tradePoint.outputResources().values()) {
                hash = 31 * hash + (prosperity >= resource.requiredProsperity() ? 1 : 0);
            }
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
        return Math.max(1L, resolvedBaseRestockTime());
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
            return (int) TradePointDefinition.DEFAULT_TICKS_PER_DAY;
        }
        syncTradePointDefinitionCache(serverLevel);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, TradePointEconomyHelper.listRefreshTime(serverLevel, effectiveTradePointId())));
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
        String resolved = TradePointEconomyHelper.registeredDefinitionId(serverLevel, effectiveTradePointId());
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
        this.visibleCargoTypes.clear();
        setChanged();
    }
}


