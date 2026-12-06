package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.network.PlayerTradeCoreSnapshotPacket;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Identity-checked name/authorization editor. It never exposes inventory slots. */
public final class PlayerTradeCoreMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointBlockEntity core;
    private final Player viewer;
    private final UUID openedPointId;
    private PlayerTradeCoreSnapshot snapshot, lastSent;

    public PlayerTradeCoreMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }
    private PlayerTradeCoreMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof PlayerTradePointBlockEntity found ? found : null, pos);
    }
    public PlayerTradeCoreMenu(int id, Inventory inventory, PlayerTradePointBlockEntity core) {
        this(id, inventory, core, core.getBlockPos());
    }
    private PlayerTradeCoreMenu(int id, Inventory inventory, PlayerTradePointBlockEntity core, BlockPos pos) {
        super(ModMenus.PLAYER_TRADE_CORE.get(), id);
        viewer = inventory.player;
        this.core = core;
        this.pos = pos.immutable();
        openedPointId = core == null ? null : core.tradePointId();
    }
    public PlayerTradePointBlockEntity core() { return core; }
    public PlayerTradeCoreSnapshot snapshot() { return snapshot; }
    public boolean accepts(Player player, int menuId, UUID pointId) {
        return containerId == menuId && java.util.Objects.equals(openedPointId, pointId) && stillValid(player);
    }
    public void acceptSnapshot(PlayerTradeCoreSnapshot state) {
        if (viewer.level().isClientSide) snapshot = state;
    }

    public void rename(String name) {
        if (!stillValid(viewer) || !core.isOwner(viewer)) return;
        core.setTradePointDisplayName(name);
        refresh();
    }

    public void refresh() {
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        var managers = core.managerSnapshot().stream()
            .sorted(Comparator.comparing(PlayerTradeManager::playerName, String.CASE_INSENSITIVE_ORDER)).toList();
        var next = new PlayerTradeCoreSnapshot(core.tradePointId(), core.ownerId(), core.ownerDisplayName(),
            core.tradePointDisplayName(), managers);
        snapshot = next;
        if (next.equals(lastSent)) return;
        lastSent = next;
        PacketDistributor.sendToPlayer(player, new PlayerTradeCoreSnapshotPacket(containerId, next));
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (lastSent == null || viewer.level().getGameTime() % 10 == 0) refresh();
    }
    @Override public boolean stillValid(Player player) {
        if (player.isSpectator()) return false;
        if (player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64) return false;
        if (player.level().isClientSide) return true; // Server owns all identity and permission checks.
        return core != null && !core.isRemoved()
            && player.level().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
            && player.level().getBlockEntity(pos) == core
            && java.util.Objects.equals(openedPointId, core.tradePointId())
            && core.isWorldUiStructureValid() && PlayerTradeFacilityAccess.isStatic(player.level(), pos)
            && (!core.hasOwner() || core.isOwner(player));
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
