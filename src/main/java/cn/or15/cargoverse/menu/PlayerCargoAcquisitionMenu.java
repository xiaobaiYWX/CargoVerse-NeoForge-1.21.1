package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.PlayerCargoAcquisitionSnapshotPacket;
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

/** Read-only product quotes with separately authorized unloading-area alignment. */
public final class PlayerCargoAcquisitionMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Player viewer;
    private final PlayerCargoTerminalBlockEntity terminal;
    private final UUID point;
    private List<PlayerCargoAcquisitionRow> rows = List.of();
    private boolean manager;
    private PlayerCargoArea.Alignment alignment = PlayerCargoArea.Alignment.CENTER;
    private PlayerCargoAcquisitionSnapshotPacket previous;
    private long refreshed = Long.MIN_VALUE;

    public PlayerCargoAcquisitionMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        super(ModMenus.PLAYER_CARGO_ACQUISITION.get(), id);
        viewer = inventory.player; pos = data.readBlockPos(); terminal = null; point = null;
    }
    public PlayerCargoAcquisitionMenu(int id, Inventory inventory, PlayerCargoTerminalBlockEntity terminal) {
        super(ModMenus.PLAYER_CARGO_ACQUISITION.get(), id);
        viewer = inventory.player; this.terminal = terminal; pos = terminal.getBlockPos(); point = terminal.tradePointId();
    }
    public List<PlayerCargoAcquisitionRow> rows() { return rows; }
    public boolean manager() { return manager; }
    public PlayerCargoArea.Alignment alignment() { return alignment; }
    public void acceptSnapshot(PlayerCargoAcquisitionSnapshotPacket packet) {
        if (!viewer.level().isClientSide) return;
        rows = packet.rows(); manager = packet.manager(); alignment = packet.alignment();
    }
    @Override public boolean stillValid(Player player) {
        if (player != viewer || !player.isAlive() || player.isSpectator()
            || player.distanceToSqr(pos.getCenter()) > 64 || !player.level().isLoaded(pos)) return false;
        if (player.level().isClientSide) return true;
        return player.level().getBlockEntity(pos) == terminal && terminal.terminalType() == PlayerCargoTerminalType.UNLOADER
            && terminal.isWorldUiStructureValid() && point != null && point.equals(terminal.tradePointId()) && terminal.core() != null;
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        long now = player.level().getGameTime();
        if (previous != null && now - refreshed < 10) return;
        refreshed = now;
        rows = PlayerCargoAcquisitionRow.project(terminal.core()).stream().limit(PlayerCargoAcquisitionSnapshotPacket.MAX_ROWS).toList();
        manager = terminal.core().canManage(player);
        alignment = terminal.areaAlignment();
        var packet = new PlayerCargoAcquisitionSnapshotPacket(containerId, rows, manager, alignment);
        if (packet.equals(previous)) return;
        previous = packet;
        PacketDistributor.sendToPlayer(player, packet);
    }
    public boolean align(ServerPlayer player, int alignmentId) {
        if (!stillValid(player) || alignmentId<0 || alignmentId>=PlayerCargoArea.Alignment.values().length) return false;
        boolean changed = terminal.setAreaAlignment(player,PlayerCargoArea.Alignment.values()[alignmentId]);
        previous = null; broadcastChanges(); return changed;
    }
    @Override public boolean clickMenuButton(Player player, int button) { return false; }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
