package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import cn.or15.cargoverse.trade.TradePointDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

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


    public boolean acceptsCargoType(String cargoType) {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return false;
        TradePointDefinition.ResourceDefinition resource = TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId())
            .inputResource(cargoType);
        return resource != null && currentProsperity() >= resource.requiredProsperity();
    }

    public List<String> acceptedCargoTypes() {
        if (!(this.level instanceof ServerLevel serverLevel) || !isTradePointBound()) return List.of();
        double prosperity = currentProsperity();
        return TradePointEconomyHelper.definition(serverLevel, effectiveTradePointId()).consumedResources().entrySet().stream()
            .filter(entry -> prosperity >= entry.getValue().requiredProsperity())
            .map(Map.Entry::getKey)
            .toList();
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        setTradePointId(tradePointId);
        setChanged();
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

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!isTradePointBound()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointProgressionService.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}


