package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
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

    private String cargoDefinitionIdsRaw = "";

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
        return this.cargoDefinitionIdsRaw;
    }

    public void setCargoDefinitionIdsRaw(String cargoDefinitionIdsRaw) {
        if (cargoDefinitionIdsRaw == null) {
            this.cargoDefinitionIdsRaw = "";
            return;
        }

        String normalized = cargoDefinitionIdsRaw.trim();
        if (normalized.length() > 4096) {
            normalized = normalized.substring(0, 4096);
        }
        this.cargoDefinitionIdsRaw = normalized;
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public void setTradeConfig(ServerLevel level,
                               String buyTypeMultipliersRaw,
                               String marketId,
                               String cargoDefinitionIdsRaw,
                               int scanOffsetX,
                               int scanOffsetY,
                               int scanOffsetZ,
                               int widthX,
                               int widthY,
                               int widthZ) {
        setBuyTypeMultipliersRaw(buyTypeMultipliersRaw);
        setMarketId(marketId);
        setCargoDefinitionIdsRaw(cargoDefinitionIdsRaw);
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
        tag.putString("CargoDefinitionIdsRaw", this.cargoDefinitionIdsRaw);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.cargoDefinitionIdsRaw = tag.getString("CargoDefinitionIdsRaw");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShipIdentifierMenu(containerId, inventory, this.worldPosition);
    }
}


