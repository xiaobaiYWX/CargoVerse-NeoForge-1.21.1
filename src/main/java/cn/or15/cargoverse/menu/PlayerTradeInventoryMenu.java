package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Owner-only quotation editor hosted by the warehouse terminal; no item slots. */
public final class PlayerTradeInventoryMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity terminal;
    private final Player viewer;
    private final UUID openedCoreId;
    private List<PlayerWarehouseRow> syncedRows = List.of();
    private List<PlayerWarehouseRow> lastSentRows;
    private boolean vaultAvailable;
    private PlayerWarehouseType warehouseType = PlayerWarehouseType.SOLID;
    private int connectedWarehouses;
    private boolean snapshotReceived;

    public PlayerTradeInventoryMenu(int id, Inventory inventory,
                                    FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }

    private PlayerTradeInventoryMenu(int id, Inventory inventory,
                                     BlockPos pos) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity found
            ? found : null, pos);
    }

    public PlayerTradeInventoryMenu(int id, Inventory inventory,
        PlayerTradePointAuxiliaryBlockEntity terminal) {
        this(id, inventory, terminal, terminal.getBlockPos());
    }

    private PlayerTradeInventoryMenu(int id, Inventory inventory,
        PlayerTradePointAuxiliaryBlockEntity terminal, BlockPos pos) {
        super(ModMenus.PLAYER_TRADE_INVENTORY.get(), id);
        this.viewer = inventory.player;
        this.terminal = terminal;
        this.pos = pos.immutable();
        var core = terminal == null ? null : terminal.core();
        this.openedCoreId = core == null ? null : core.tradePointId();
        if (terminal != null) warehouseType = terminal.warehouseType();
    }

    public BlockPos blockPos() { return pos; }

    public PlayerTradePointAuxiliaryBlockEntity terminal() { return terminal; }

    public PlayerTradePointBlockEntity core() {
        return terminal == null ? null : terminal.core();
    }

    public List<PlayerWarehouseRow> rows() { return syncedRows; }

    public boolean vaultAvailable() { return vaultAvailable; }
    public PlayerWarehouseType warehouseType() { return warehouseType; }
    public boolean snapshotReceived() { return snapshotReceived; }
    public boolean warehouseConnected(PlayerWarehouseType type) { return type.connected(connectedWarehouses); }
    public boolean editingImplementedWarehouse() {
        return terminal != null && (terminal.warehouseType()==PlayerWarehouseType.SOLID || terminal.warehouseType().cargoKind().isFluid());
    }
    public boolean editingSolidWarehouse() {
        return terminal != null && terminal.warehouseType() == PlayerWarehouseType.SOLID;
    }
    public void selectWarehouse(net.minecraft.server.level.ServerPlayer player, PlayerWarehouseType type) {
        if (player != viewer || !stillValid(player) || !terminal.selectWarehouse(player, type)) return;
        // Force an immediate acknowledgement even if rows stay empty across two disconnected types.
        lastSentRows = null;
        broadcastChanges();
    }

    public void acceptSnapshot(List<PlayerWarehouseRow> rows, PlayerWarehouseType type, int connections) {
        if (!viewer.level().isClientSide) return;
        syncedRows = rows.stream().filter(row -> row.units() > 0).toList();
        warehouseType = type;
        connectedWarehouses = connections;
        vaultAvailable = type.connected(connections);
        snapshotReceived = true;
    }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof net.minecraft.server.level.ServerPlayer player) || !stillValid(player)
            || lastSentRows != null && player.level().getGameTime() % 10 != 0) return;
        var core = core();
        var type = terminal.warehouseType();
        int connections = core.connectedWarehouses();
        if (type == PlayerWarehouseType.SOLID) core.refreshWarehouseSnapshot();
        var rows = type == PlayerWarehouseType.SOLID && type.connected(connections)
            ? core.warehouseRows().stream().filter(row -> row.units() > 0).toList()
            : type.cargoKind().isFluid() && type.connected(connections)
                ? core.fluidWarehouseRows() : type == PlayerWarehouseType.LIVING && type.connected(connections)
                    ? core.livingWarehouseRows() : List.<PlayerWarehouseRow>of();
        boolean available = type.connected(connections);
        if (lastSentRows != null && lastSentRows.equals(rows) && warehouseType == type && connectedWarehouses == connections) return;
        lastSentRows = rows;
        vaultAvailable = available;
        warehouseType = type;
        connectedWarehouses = connections;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
            new cn.or15.cargoverse.network.PlayerTradeGoodsSnapshotPacket(containerId, rows, type, connections));
    }

    @Override public boolean stillValid(Player player) {
        return !player.isSpectator() && terminal != null
            && player.distanceToSqr(pos.getCenter()) <= 64.0D
            && player.level().hasChunkAt(pos)
            && cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess
                .isStatic(player.level(), pos)
            && player.level().getBlockEntity(pos) == terminal
            && !terminal.isRemoved()
            && terminal.isWorldUiStructureValid()
            && terminal.isWarehouseTerminal()
            && (player.level().isClientSide || core() != null && core().isOwner(player)
                && Objects.equals(openedCoreId, core().tradePointId()));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
