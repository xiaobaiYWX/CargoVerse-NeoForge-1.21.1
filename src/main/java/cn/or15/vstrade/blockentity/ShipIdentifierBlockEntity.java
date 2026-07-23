package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.trade.CargoBuybackDefinition;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.trade.TradePointDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class ShipIdentifierBlockEntity extends AbstractShipSensorBlockEntity {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private static final int DEFAULT_SCAN_WIDTH = 5;

    public ShipIdentifierBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SELL_TERMINAL.get(), pos, blockState);
        setScanWidths(DEFAULT_SCAN_WIDTH, DEFAULT_SCAN_WIDTH, DEFAULT_SCAN_WIDTH);
    }

    @Override
    protected int defaultScanWidth() {
        return DEFAULT_SCAN_WIDTH;
    }

    @Override
    protected int defaultScanHeight() {
        return DEFAULT_SCAN_WIDTH;
    }

    @Override
    protected CompoundTag buildCandidateTag(ScannedShip scanned) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ShipId", scanned.shipId());
        tag.putString("ShipName", scanned.slug());
        tag.putString("RawShipName", scanned.rawSlug());
        tag.putString("RuntimeId", scanned.runtimeId());
        tag.putString("OwnerId", scanned.ownerId());
        tag.putString("PresetId", scanned.presetId());
        tag.putString("CargoType", scanned.cargoType());
        tag.putString("CargoLevel", scanned.cargoLevel());
        tag.putDouble("Distance", scanned.distance());
        tag.putDouble("PosX", scanned.posX());
        tag.putDouble("PosY", scanned.posY());
        tag.putDouble("PosZ", scanned.posZ());
        return tag;
    }

    @Override
    protected Component getDisplayTitle() {
        return Component.translatable("block.cargoverse.sell_terminal");
    }

    public String getCargoDefinitionIdsRaw() {
        return String.join(", ", selectedBuybackCargoTypes().keySet());
    }

    public Map<String, String> selectedBuybackCargoTypes() {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return Map.of();
        TradePointDefinition tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        double prosperity = currentProsperity();
        List<CargoBuybackDefinition.CargoEntry> pool = new ArrayList<>();
        for (CargoBuybackDefinition.CargoEntry entry : tradePoint.buybackCargo()) {
            CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
            if (cargo != null
                && prosperity >= entry.requiredProsperity()
                && cargo.cargoTypes().keySet().stream().anyMatch(tradePoint.consumedResources()::containsKey)) {
                pool.add(entry);
            }
        }

        int targetCount = Math.max(1, TradePointEconomyHelper.initialListCount(serverLevel, effectiveTradePointId())
            + TradePointEconomyHelper.displayCountBonus(serverLevel, effectiveTradePointId(), tradePoint.consumedResources().keySet()));
        long refreshTime = Math.max(1L, TradePointEconomyHelper.listRefreshTime(serverLevel, effectiveTradePointId()));
        long refreshIndex = serverLevel.getGameTime() / refreshTime;
        Random random = new Random(this.worldPosition.asLong() ^ refreshIndex * 0xD1B54A32D192ED03L);
        Map<String, String> selected = new LinkedHashMap<>();
        while (!pool.isEmpty() && selected.size() < targetCount) {
            long totalWeight = pool.stream().mapToLong(CargoBuybackDefinition.CargoEntry::weight).sum();
            long roll = random.nextLong(Math.max(1L, totalWeight));
            int index = pool.size() - 1;
            for (int i = 0; i < pool.size(); i++) {
                roll -= pool.get(i).weight();
                if (roll < 0L) {
                    index = i;
                    break;
                }
            }
            CargoBuybackDefinition.CargoEntry picked = pool.remove(index);
            if (selected.containsKey(picked.cargoDefinitionId())) continue;
            CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(picked.cargoDefinitionId());
            String cargoType = pickConsumedCargoType(cargo, tradePoint, random);
            if (!cargoType.isBlank()) selected.put(picked.cargoDefinitionId(), cargoType);
        }
        return Collections.unmodifiableMap(selected);
    }

    public String selectedBuybackCargoType(String cargoDefinitionId) {
        return selectedBuybackCargoTypes().getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, "");
    }

    private static String pickConsumedCargoType(CargoDefinition cargo, TradePointDefinition tradePoint, Random random) {
        if (cargo == null) return "";
        List<Map.Entry<String, CargoDefinition.CargoTypeVariant>> candidates = cargo.cargoTypes().entrySet().stream()
            .filter(entry -> tradePoint.consumedResources().containsKey(entry.getKey()))
            .toList();
        if (candidates.isEmpty()) return "";
        long totalWeight = candidates.stream().mapToLong(entry -> entry.getValue().weight()).sum();
        long roll = random.nextLong(Math.max(1L, totalWeight));
        for (Map.Entry<String, CargoDefinition.CargoTypeVariant> candidate : candidates) {
            roll -= candidate.getValue().weight();
            if (roll < 0L) return candidate.getKey();
        }
        return candidates.get(candidates.size() - 1).getKey();
    }

    public boolean acceptsCargoType(String cargoType) {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return false;
        return TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId()).consumedResources().containsKey(cn.or15.vstrade.trade.CargoType.normalize(cargoType));
    }

    public List<String> acceptedCargoTypes() {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return List.of();
        return List.copyOf(TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId()).consumedResources().keySet());
    }

    public void setTradeConfig(ServerLevel level,
                               String tradePointId,
                               int scanOffsetX,
                               int scanOffsetY,
                               int scanOffsetZ,
                               int widthX,
                               int widthY,
                               int widthZ) {
        setTradePointId(tradePointId);
        syncTradePointDefinitionCache(level);
        setScanOffsetX(scanOffsetX);
        setScanOffsetY(scanOffsetY);
        setScanOffsetZ(scanOffsetZ);
        setScanWidths(widthX, widthY, widthZ);
        markUpdated();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShipIdentifierMenu(containerId, inventory, this.worldPosition);
    }

    private CargoBuybackDefinition terminalDefinition() {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return null;
        var tradePoint = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId());
        return new CargoBuybackDefinition(tradePoint.id(), tradePoint.buybackCargo());
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!isTradePointBound()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointEconomyHelper.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}


