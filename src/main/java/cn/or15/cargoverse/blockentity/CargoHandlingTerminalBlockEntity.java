package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.CargoHandlingService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

public final class CargoHandlingTerminalBlockEntity extends AbstractShipSensorBlockEntity {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private static final int DEFAULT_SCAN_WIDTH = 5;

    public CargoHandlingTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_HANDLING_TERMINAL.get(), pos, state);
        setScanWidths(DEFAULT_SCAN_WIDTH, DEFAULT_SCAN_WIDTH, DEFAULT_SCAN_WIDTH);
    }

    @Override protected int defaultScanWidth() { return DEFAULT_SCAN_WIDTH; }
    @Override protected int defaultScanHeight() { return DEFAULT_SCAN_WIDTH; }

    public void open(ServerPlayer player) {
        CargoHandlingService.Snapshot snapshot = CargoHandlingService.buildSnapshot(player, this);
        player.openMenu(this, buf -> CargoHandlingTerminalMenu.writeSnapshot(buf, worldPosition,
            getTradePointId(), getScanOffsetX(), getScanOffsetY(), getScanOffsetZ(),
            getScanWidthX(), getScanWidthY(), getScanWidthZ(),
            CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID()),
            snapshot.supplies(), snapshot.containers(), snapshot.previews()));
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        setTradePointId(tradePointId);
        setChanged();
    }

    public void setTradeConfig(ServerLevel level, String tradePointId,
                               int offsetX, int offsetY, int offsetZ,
                               int widthX, int widthY, int widthZ) {
        setTradePointId(tradePointId);
        syncTradePointDefinitionCache(level);
        setScanOffsetX(offsetX);
        setScanOffsetY(offsetY);
        setScanOffsetZ(offsetZ);
        setScanWidths(widthX, widthY, widthZ);
        scanNearbyShips(level);
        markUpdated();
    }

    @Override protected CompoundTag buildCandidateTag(ShipSensorScanResult scanned) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ShipId", scanned.shipId());
        tag.putString("ShipName", scanned.slug());
        tag.putString("OwnerId", scanned.ownerId());
        tag.putString("CargoGood", scanned.cargoGood());
        tag.putDouble("Distance", scanned.distance());
        return tag;
    }

    @Override protected Component getDisplayTitle() {
        return Component.translatable("block.cargoverse.cargo_handling_terminal");
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
    }

    @Override public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CargoHandlingTerminalMenu(containerId, inventory, worldPosition);
    }
}
