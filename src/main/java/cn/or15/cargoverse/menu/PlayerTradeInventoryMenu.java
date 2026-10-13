package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Owner-only inventory and price configuration for a player trade point. */
public final class PlayerTradeInventoryMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity terminal;
    private long cachedRowsRevision = Long.MIN_VALUE;
    private List<PlayerWarehouseRow> cachedRows = List.of();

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
            && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
