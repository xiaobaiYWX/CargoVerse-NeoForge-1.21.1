package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.network.NaturalCargoAcquisitionSnapshotPacket;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;

/** A quotation viewer. Card selection is entirely local to its screen, never terminal state. */
public final class NaturalCargoAcquisitionMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Player viewer;
    private final CargoUnloaderBlockEntity terminal;
    private final String point;
    private List<NaturalCargoAcquisitionRow> rows = List.of();
    private List<NaturalCargoAcquisitionRow> lastRows;
    private long refreshed = Long.MIN_VALUE;

    public NaturalCargoAcquisitionMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        super(ModMenus.NATURAL_CARGO_ACQUISITION.get(), id);
        pos = data.readBlockPos();
        viewer = inventory.player;
        terminal = null;
        point = "";
    }

    public NaturalCargoAcquisitionMenu(int id, Inventory inventory, CargoUnloaderBlockEntity terminal) {
        super(ModMenus.NATURAL_CARGO_ACQUISITION.get(), id);
        this.terminal = terminal;
        pos = terminal.getBlockPos();
        viewer = inventory.player;
        point = terminal.getTradePointId();
    }

    public List<NaturalCargoAcquisitionRow> rows() { return rows; }

    public void acceptSnapshot(List<NaturalCargoAcquisitionRow> rows) {
        if (viewer.level().isClientSide) this.rows = List.copyOf(rows);
    }

    @Override public boolean stillValid(Player player) {
        if (player != viewer || !player.isAlive() || player.isSpectator()
            || player.distanceToSqr(pos.getCenter()) > 64 || !player.level().isLoaded(pos)) return false;
        if (player.level().isClientSide) return true;
        return player.level().getBlockEntity(pos) == terminal && terminal.isWorldUiStructureValid()
            && point.equals(terminal.getTradePointId())
            && TradePointRegistrationService.isActive(((ServerPlayer) player).serverLevel(), point);
    }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        long tick = player.level().getGameTime();
        if (lastRows != null && tick - refreshed < 10) return;
        refreshed = tick;
        rows = NaturalCargoAcquisitionRow.projectAll(player.serverLevel(), point, player.getUUID());
        if (rows.equals(lastRows)) return;
        lastRows = rows;
        PacketDistributor.sendToPlayer(player, new NaturalCargoAcquisitionSnapshotPacket(containerId, rows));
    }

    /** No menu button packet can select surface cargo, create a confirmation or transact. */
    @Override public boolean clickMenuButton(Player player, int button) { return false; }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
