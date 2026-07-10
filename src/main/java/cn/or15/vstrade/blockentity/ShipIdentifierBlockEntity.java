package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.trade.CargoBuybackDefinition;
import cn.or15.vstrade.trade.CargoBuybackDefinitionReloadListener;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

public class ShipIdentifierBlockEntity extends AbstractShipSensorBlockEntity {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private static final int DEFAULT_SCAN_WIDTH = 5;

    private String terminalDefinitionId = "";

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
        CargoBuybackDefinition definition = terminalDefinition();
        if (definition != null) {
            double prosperity = currentProsperity();
            return definition.cargo().stream()
                .filter(entry -> prosperity >= entry.requiredProsperity())
                .map(CargoBuybackDefinition.CargoEntry::cargoDefinitionId)
                .distinct()
                .collect(java.util.stream.Collectors.joining(", "));
        }
        return "";
    }

    public String getTerminalDefinitionId() {
        return this.terminalDefinitionId;
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public void setTradeConfig(ServerLevel level,
                               String terminalDefinitionId,
                               String tradePointId,
                               int scanOffsetX,
                               int scanOffsetY,
                               int scanOffsetZ,
                               int widthX,
                               int widthY,
                               int widthZ) {
        this.terminalDefinitionId = normalize(terminalDefinitionId, 256);
        setTradePointId(tradePointId);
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
        tag.putString("TerminalDefinitionId", this.terminalDefinitionId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.terminalDefinitionId = normalize(tag.getString("TerminalDefinitionId"), 256);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShipIdentifierMenu(containerId, inventory, this.worldPosition);
    }

    private CargoBuybackDefinition terminalDefinition() {
        return CargoBuybackDefinitionReloadListener.INSTANCE.get(this.terminalDefinitionId);
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        String effectiveTradePointId = getTradePointId().isBlank() ? pointKey() : getTradePointId();
        return TradePointEconomyHelper.currentProsperity(serverLevel, effectiveTradePointId);
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}


