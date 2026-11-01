package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.playertrade.CoreRegistrationHold;
import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.network.PlayerTradeCoreSnapshotPacket;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Identity-checked lifecycle/authorization editor. It never exposes inventory slots. */
public final class PlayerTradeCoreMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointBlockEntity core;
    private final Player viewer;
    private UUID openedPointId;
    private final CoreRegistrationHold hold = new CoreRegistrationHold();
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
    public void begin(CoreRegistrationHold.Operation operation) {
        if (!stillValid(viewer) || operation == CoreRegistrationHold.Operation.NONE) return;
        if (operation == CoreRegistrationHold.Operation.REGISTER ? core.hasOwner() : !core.isOwner(viewer)) return;
        if (operation == CoreRegistrationHold.Operation.REGISTER && !registrationAllowed()) {
            hold.clear();
            limitReached();
            refresh();
            return;
        }
        hold.begin(operation, Util.getMillis());
        refresh();
    }
    public void cancel() { hold.clear(); refresh(); }
    public void confirm(CoreRegistrationHold.Operation operation, UUID token) {
        if (!stillValid(viewer) || !hold.consume(operation, token, Util.getMillis())) { refresh(); return; }
        if (!(viewer instanceof ServerPlayer player)) return;
        if (operation == CoreRegistrationHold.Operation.REGISTER && !core.hasOwner()) {
            if (core.setOwner(player.getUUID(), player.getGameProfile().getName())) {
                message("registered");
            } else {
                limitReached();
            }
        } else if (operation == CoreRegistrationHold.Operation.DEREGISTER && core.isOwner(player)) {
            var wallet = core.deregister();
            if (!wallet.isEmpty()) player.getInventory().placeItemBackInInventory(wallet);
            openedPointId = core.tradePointId();
            message("deregistered");
        }
        refresh();
    }
    public void rename(String name) {
        if (!stillValid(viewer) || !core.isOwner(viewer)) return;
        core.setTradePointDisplayName(name);
        refresh();
    }
    private boolean registrationAllowed() {
        return !core.hasOwner() && viewer instanceof ServerPlayer player
            && PlayerTradePointSavedData.get(player.serverLevel()).canRegister(core.tradePointId(),
                player.getUUID(), CargoVerseConfig.playerTradePointMaxPerOwner());
    }
    private void limitReached() {
        viewer.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.limit_reached",
            CargoVerseConfig.playerTradePointMaxPerOwner()), true);
    }
    private void message(String key) {
        viewer.displayClientMessage(Component.translatable("message.cargoverse.player_trade_core." + key), true);
    }
    public void refresh() {
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        boolean allowed = registrationAllowed();
        if (hold.operation() == CoreRegistrationHold.Operation.REGISTER && !allowed) {
            hold.clear();
            limitReached();
        }
        var managers = core.managerSnapshot().stream()
            .sorted(Comparator.comparing(PlayerTradeManager::playerName, String.CASE_INSENSITIVE_ORDER)).toList();
        var next = new PlayerTradeCoreSnapshot(core.tradePointId(), core.ownerId(), core.ownerDisplayName(),
            core.tradePointDisplayName(), allowed, managers, hold.operation(), hold.token());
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
            && player.level().hasChunkAt(pos)
            && player.level().getBlockEntity(pos) == core
            && java.util.Objects.equals(openedPointId, core.tradePointId())
            && core.isWorldUiStructureValid() && PlayerTradeFacilityAccess.isStatic(player.level(), pos)
            && (!core.hasOwner() || core.isOwner(player));
    }
    @Override public void removed(Player player) { hold.clear(); super.removed(player); }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
