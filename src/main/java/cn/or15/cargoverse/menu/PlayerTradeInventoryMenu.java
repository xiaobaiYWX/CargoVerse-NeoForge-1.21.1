package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.network.ClearPlayerWarehousePacket;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.HashMap;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Management-authorized inventory and price configuration. */
public final class PlayerTradeInventoryMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity terminal;
    private long cachedRowsRevision = Long.MIN_VALUE;
    private List<PlayerWarehouseRow> cachedRows = List.of();
    private long warehouseClearStartedAt = -1L;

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
        this.terminal = terminal;
        this.pos = pos.immutable();
    }

    public BlockPos blockPos() { return pos; }

    public PlayerTradePointAuxiliaryBlockEntity terminal() { return terminal; }

    /** Starts an owner-only, server-timed destructive warehouse action. */
    public void startWarehouseClear(ServerPlayer player) {
        if (!canOwnerClear(player)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.owner_only"), true);
            warehouseClearStartedAt = -1L;
            return;
        }
        warehouseClearStartedAt = Util.getMillis();
    }

    public void cancelWarehouseClear() {
        warehouseClearStartedAt = -1L;
    }

    /** Completes only after the same open menu has held the action for 5 s. */
    public void confirmWarehouseClear(ServerPlayer player) {
        long startedAt = warehouseClearStartedAt;
        warehouseClearStartedAt = -1L;
        if (!canOwnerClear(player)) return;
        if (startedAt < 0L || Util.getMillis() - startedAt
            < ClearPlayerWarehousePacket.HOLD_MILLIS) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_inventory.hold_incomplete"),
                true);
            return;
        }
        terminal.destroyWarehouseInventory(player);
    }

    private boolean canOwnerClear(ServerPlayer player) {
        return terminal != null && terminal.core() != null
            && terminal.core().isOwner(player);
    }

    public List<PlayerWarehouseRow> rows() {
        if (terminal == null) return List.of();
        long revision = terminal.uiRevision();
        if (revision == cachedRowsRevision) return cachedRows;
        var synced = new HashMap<String, PlayerWarehouseRow>();
        terminal.warehouseRows().forEach(row ->
            synced.put(row.cargoGoodId(), row));
        cachedRows = PlayerTradeGoodCatalog.goods().stream().map(good -> {
            PlayerWarehouseRow row = synced.get(good.id().toString());
            return row == null ? PlayerWarehouseRow.unconfigured(
                good.id().toString(), good.baseValue()) : row;
        }).toList();
        cachedRowsRevision = revision;
        return cachedRows;
    }

    @Override public boolean stillValid(Player player) {
        return terminal != null
            && terminal.core() != null
            && terminal.core().canManage(player)
            && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
