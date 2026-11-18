package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.PlayerCargoAcquisitionSnapshotPacket;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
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

/** Read-only public product quotes; area settings belong to the administrator menu. */
public final class PlayerCargoAcquisitionMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Player viewer;
    private final PlayerCargoTerminalBlockEntity terminal;
    private final UUID point;
    private List<PlayerCargoAcquisitionRow> rows = List.of();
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
    public void acceptSnapshot(PlayerCargoAcquisitionSnapshotPacket packet) {
        if (!viewer.level().isClientSide) return;
        rows = packet.rows();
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
        rows = PlayerCargoAcquisitionRow.project(terminal).stream().limit(PlayerCargoAcquisitionSnapshotPacket.MAX_ROWS).toList();
        var packet = new PlayerCargoAcquisitionSnapshotPacket(containerId, rows);
        if (packet.equals(previous)) return;
        previous = packet;
        PacketDistributor.sendToPlayer(player, packet);
    }
    @Override public boolean clickMenuButton(Player player, int button) { return false; }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
