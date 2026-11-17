package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.PlayerCargoSalesSnapshotPacket;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerCargoArea;
import cn.or15.cargoverse.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.UUID;

/** Public product selection, with separately authorized loading-area settings. */
public final class PlayerCargoSalesMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Player viewer;
    private final PlayerCargoTerminalBlockEntity terminal;
    private final UUID point;
    private List<PlayerCargoSalesRow> rows = List.of();
    private String selected = "";
    private boolean manager;
    private PlayerCargoArea.Alignment alignment = PlayerCargoArea.Alignment.CENTER;
    private PlayerCargoSalesSnapshotPacket previous;
    private long refreshed = Long.MIN_VALUE;

    public PlayerCargoSalesMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        super(ModMenus.PLAYER_CARGO_SALES.get(), id);
        viewer = inventory.player; pos = data.readBlockPos(); terminal = null; point = null;
    }
    public PlayerCargoSalesMenu(int id, Inventory inventory, PlayerCargoTerminalBlockEntity terminal) {
        super(ModMenus.PLAYER_CARGO_SALES.get(), id);
        viewer = inventory.player; this.terminal = terminal; pos = terminal.getBlockPos(); point = terminal.tradePointId();
    }
    public List<PlayerCargoSalesRow> rows() { return rows; }
    public String selected() { return selected; }
    public boolean manager() { return manager; }
    public PlayerCargoArea.Alignment alignment() { return alignment; }
    public void acceptSnapshot(PlayerCargoSalesSnapshotPacket packet) {
        if (!viewer.level().isClientSide) return;
        rows = packet.rows(); selected = packet.selected(); manager = packet.manager(); alignment = packet.alignment();
    }
    @Override public boolean stillValid(Player player) {
        if (player != viewer || !player.isAlive() || player.isSpectator()
            || player.distanceToSqr(pos.getCenter()) > 64 || !player.level().isLoaded(pos)) return false;
        if (player.level().isClientSide) return true;
        return player.level().getBlockEntity(pos) == terminal && terminal.terminalType() == PlayerCargoTerminalType.LOADER
            && terminal.isWorldUiStructureValid() && point != null && point.equals(terminal.tradePointId()) && terminal.core() != null;
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        long now = player.level().getGameTime();
        if (previous != null && now - refreshed < 10) return;
        refreshed = now;
        rows = terminal.saleOffers().stream().limit(PlayerCargoSalesSnapshotPacket.MAX_ROWS).map(PlayerCargoSalesRow::from).toList();
        selected = terminal.selectedSaleKey();
        manager = terminal.core().canManage(player);
        alignment = terminal.areaAlignment();
        var packet = new PlayerCargoSalesSnapshotPacket(containerId, rows, selected, manager, alignment);
        if (packet.equals(previous)) return;
        previous = packet;
        PacketDistributor.sendToPlayer(player, packet);
    }
    public boolean select(ServerPlayer player, String key) {
        if (!stillValid(player)) return false;
        boolean changed = terminal.selectCargo(key);
        previous = null; broadcastChanges(); return changed;
    }
    public boolean align(ServerPlayer player, int alignmentId) {
        if (!stillValid(player) || alignmentId<0 || alignmentId>=PlayerCargoArea.Alignment.values().length) return false;
        boolean changed = terminal.setAreaAlignment(player,PlayerCargoArea.Alignment.values()[alignmentId]);
        previous = null; broadcastChanges(); return changed;
    }
    @Override public boolean clickMenuButton(Player player, int button) { return false; }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
