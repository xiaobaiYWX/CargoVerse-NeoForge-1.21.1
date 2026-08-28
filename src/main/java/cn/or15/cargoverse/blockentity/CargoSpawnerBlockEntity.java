package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.ship.CargoContainerSpawner;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointProgressionService;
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
    private long lastSpawnedShipId = -1L;
    private String lastResult = "";

    public CargoSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_ASSEMBLY_TERMINAL.get(), pos, blockState);
    }

    public void setTerminalConfig(String tradePointId,
                                  int spawnOffsetX,
                                  int spawnOffsetY,
                                  int spawnOffsetZ) {
        this.config.update(tradePointId, spawnOffsetX, spawnOffsetY, spawnOffsetZ);
        syncTradePointDefinitionCache();
        markUpdated();
    }

    public CargoContainerSpawnResult spawnEmptyContainer(ServerLevel level,
                                                                   CargoContainerOfferService.Offer offer,
                                                                   CargoContainerInstance asset,
                                                                   BlockPos terminalOffset) {
        CargoContainerSpawnResult result = CargoContainerSpawner.spawn(
            level, offer, asset, this.worldPosition, terminalOffset);
        applyResult(result);
        return result;
    }

    public String getTradePointId() {
        return this.config.tradePointId();
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        if (!this.config.bindGenerated(tradePointId)) return;
        setChanged();
    }

    public String getCargoDefinitionIdsRaw() {
        return hasBoundTradePoint() ? String.join(", ", CargoContainerOfferService.containerIds()) : "";
    }

    public int getDisplayCount() {
        return hasBoundTradePoint() ? Math.max(1, CargoContainerOfferService.containerIds().size()) : 0;
    }

    public String getWeightsRaw() {
        return hasBoundTradePoint() ? CargoContainerOfferService.containerIds().stream()
            .map(id -> id + "=1").collect(java.util.stream.Collectors.joining(", ")) : "";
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
        return hasBoundTradePoint() ? CargoContainerOfferService.containerIds() : List.of();
    }

    public String displayedCargoDefinitionId(String saleSlotKey) {
        return normalize(saleSlotKey, 256);
    }

    public static String definitionIdFromSaleSlot(String saleSlotKey) {
        return normalize(saleSlotKey, 256);
    }

    public String displayedCargoGood(String saleSlotKey) {
        return CargoGood.NONE.id();
    }

    public Map<String, String> currentDisplayedCargoGoods() {
        Map<String, String> out = new LinkedHashMap<>();
        currentDisplayedCargoDefinitionIds().forEach(id -> out.put(id, CargoGood.NONE.id()));
        return Map.copyOf(out);
    }

    public Map<String, Integer> currentRequiredProsperity() {
        Map<String, Integer> out = new LinkedHashMap<>();
        currentDisplayedCargoDefinitionIds().forEach(id -> out.put(id, 0));
        return Map.copyOf(out);
    }

    public int requiredProsperity(String saleSlotKey) {
        return currentRequiredProsperity().getOrDefault(normalize(saleSlotKey, 320), 0);
    }

    public int prosperityLevel() { return (int) currentProsperity(); }

    public List<String> sellableCargoGoods() {
        return List.of();
    }

    public int displayRemainingStock(String saleSlotKey) {
        return hasBoundTradePoint() ? -1 : 0;
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public long getLastSpawnedShipId() {
        return lastSpawnedShipId;
    }

    public void clearLastSpawnedData(String resultMessage) {
        this.lastSpawnedShipId = -1L;
        this.lastResult = normalize(resultMessage, 128);
        markUpdated();
    }

    private void applyResult(CargoContainerSpawnResult result) {
        this.lastSpawnedShipId = result.success() ? result.containerId() : -1L;
        this.lastResult = result.message();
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
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.cargo_assembly_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoSpawnerMenu(containerId, inventory, this.worldPosition, this.config.tradePointId(), getCargoDefinitionIdsRaw(), currentDisplayedCargoDefinitionIds(), getDisplayCount(), getWeightsRaw(), getSpawnOffsetX(), getSpawnOffsetY(), getSpawnOffsetZ(), "S", (int) currentProsperity(), Map.of(), Map.of(), Map.of(), currentRequiredProsperity(), Map.of(), Map.of(), sellableCargoGoods(), false);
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

}


