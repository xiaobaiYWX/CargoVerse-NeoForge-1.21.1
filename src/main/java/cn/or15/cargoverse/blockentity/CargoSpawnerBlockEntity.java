package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.ship.CargoDefinitionSpawner;
import cn.or15.cargoverse.trade.CargoSaleDefinition;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointDynamicStateService;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointSaleSlot;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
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
import java.util.List;
import java.util.Map;

public class CargoSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    private final CargoSpawnerConfig config = new CargoSpawnerConfig();
    private final CargoSpawnerSaleRound saleRound = new CargoSpawnerSaleRound();
    private final CargoSpawnerStockService stockService = new CargoSpawnerStockService();
    private long lastSpawnedShipId = -1L;
    private String lastResult = "";

    public CargoSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BUY_TERMINAL.get(), pos, blockState);
    }

    public void setTerminalConfig(String tradePointId,
                                  int spawnOffsetX,
                                  int spawnOffsetY,
                                  int spawnOffsetZ) {
        boolean bindingChanged = this.config.update(tradePointId, spawnOffsetX, spawnOffsetY, spawnOffsetZ);
        syncTradePointDefinitionCache();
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
        return this.config.tradePointId();
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        if (!this.config.bindGenerated(tradePointId)) return;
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
            return TradePointDynamicStateService.maximumListCount((ServerLevel) this.level, effectiveTradePointId());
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
        return this.config.spawnOffsetX();
    }

    public int getSpawnOffsetY() {
        return this.config.spawnOffsetY();
    }

    public int getSpawnOffsetZ() {
        return this.config.spawnOffsetZ();
    }

    public List<String> currentDisplayedCargoDefinitionIds() {
        ensureSaleRound();
        return this.saleRound.keys();
    }

    public String displayedCargoDefinitionId(String saleSlotKey) {
        return definitionIdFromSaleSlot(saleSlotKey);
    }

    public static String saleSlotKey(String cargoDefinitionId, String cargoType) {
        return CargoSpawnerSaleRound.key(cargoDefinitionId, cargoType);
    }

    public static String definitionIdFromSaleSlot(String saleSlotKey) {
        return CargoSpawnerSaleRound.definitionIdFromKey(saleSlotKey);
    }

    public static String cargoTypeFromSaleSlot(String saleSlotKey) {
        return CargoSpawnerSaleRound.cargoTypeFromKey(saleSlotKey);
    }

    public int remainingStock(String saleSlotKey) {
        ensureSaleRound();
        return availableCargoCount(saleSlotKey);
    }

    public String displayedCargoType(String saleSlotKey) {
        ensureSaleRound();
        return this.saleRound.cargoType(saleSlotKey);
    }

    public Map<String, String> currentDisplayedCargoTypes() {
        ensureSaleRound();
        return this.saleRound.cargoTypes();
    }

    public Map<String, Integer> currentRequiredProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) return Map.of();
        Map<String, Integer> out = new LinkedHashMap<>();
        for (TradePointSaleSlot slot : TradePointDynamicStateService.saleSlots(serverLevel, effectiveTradePointId())) {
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
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(serverLevel, effectiveTradePointId());
        double prosperity = currentProsperity();
        return tradePoint.outputResources().entrySet().stream()
            .filter(entry -> prosperity >= entry.getValue().requiredProsperity())
            .map(Map.Entry::getKey)
            .toList();
    }

    public int displayRemainingStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        if (!this.saleRound.contains(id)) return 0;
        return availableCargoCount(id);
    }

    public boolean hasStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        return this.saleRound.contains(id) && availableCargoCount(id) > 0;
    }

    public boolean consumeStock(String saleSlotKey) {
        ensureSaleRound();
        String id = normalize(saleSlotKey, 320);
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        return this.stockService.consume(serverLevel, effectiveTradePointId(), this.saleRound, id);
    }

    private int availableCargoCount(String saleSlotKey) {
        String id = normalize(saleSlotKey, 320);
        if (!(this.level instanceof ServerLevel serverLevel)) return 0;
        return this.stockService.available(serverLevel, effectiveTradePointId(), this.saleRound, id);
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
        syncTradePointDefinitionCache();
        CargoSpawnerPersistence.save(tag, new CargoSpawnerPersistence.State(this.config.tradePointId(),
            this.config.cachedTradePointDefinitionId(), this.config.spawnOffsetX(), this.config.spawnOffsetY(), this.config.spawnOffsetZ(),
            this.lastSpawnedShipId, this.lastResult));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CargoSpawnerPersistence.State state = CargoSpawnerPersistence.load(tag);
        this.config.load(state);
        this.lastSpawnedShipId = state.lastSpawnedShipId();
        this.lastResult = state.lastResult();
        this.saleRound.clear();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.buy_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.config.tradePointId(), getCargoDefinitionIdsRaw(), currentDisplayedCargoDefinitionIds(), getDisplayCount(), getWeightsRaw(), getSpawnOffsetX(), getSpawnOffsetY(), getSpawnOffsetZ(), "S", (int) currentProsperity(), Map.of(), Map.of(), Map.of(), currentRequiredProsperity(), Map.of(), Map.of(), sellableCargoTypes(), false);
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

    private CargoSaleDefinition terminalDefinition() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) return null;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(serverLevel, effectiveTradePointId());
        return new CargoSaleDefinition(tradePoint.id(), tradePoint.saleCargo());
    }

    private boolean hasAvailableOutputType(String cargoDefinitionId) {
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        if (cargo == null) return false;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(serverLevel, effectiveTradePointId());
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
        List<TradePointSaleSlot> sharedSlots = TradePointDynamicStateService.saleSlots(serverLevel, effectiveTradePointId());
        if (this.saleRound.synchronize(sharedSlots)) setChanged();
    }

    private String effectiveTradePointId() {
        return this.config.tradePointId();
    }

    private boolean hasBoundTradePoint() {
        if (!this.config.isBound() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointRegistrationService.isActive(serverLevel, effectiveTradePointId());
    }

    private void syncTradePointDefinitionCache() {
        if (this.level instanceof ServerLevel serverLevel) {
            syncTradePointDefinitionCache(serverLevel);
        }
    }

    private void syncTradePointDefinitionCache(ServerLevel serverLevel) {
        if (!this.config.isBound()) return;
        String resolved = TradePointRegistrationService.registeredDefinitionId(serverLevel, effectiveTradePointId());
        if (this.config.updateCachedDefinition(resolved)) setChanged();
    }

    private void clearSaleRound() {
        if (this.saleRound.clear()) setChanged();
    }
}


