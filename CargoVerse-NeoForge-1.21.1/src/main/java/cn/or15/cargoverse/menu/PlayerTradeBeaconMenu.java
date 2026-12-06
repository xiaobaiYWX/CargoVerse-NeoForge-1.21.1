package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.network.PlayerTerminalStationsPacket;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import cn.or15.cargoverse.playertrade.PlayerTradeStationBinding;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Station binding and marker name editor for the beacon administrator. */
public final class PlayerTradeBeaconMenu extends AbstractContainerMenu implements PlayerTerminalBindingMenu {
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity beacon;
    private UUID openedCoreId;
    private final Player viewer;
    private List<Station> stations = List.of(), lastStations;
    private UUID bound, lastBound;
    private long nextStationRefresh;
    private final String initialName;

    public PlayerTradeBeaconMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH));
    }
    private PlayerTradeBeaconMenu(int id, Inventory inventory, BlockPos pos, String name) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity found ? found : null, pos, name);
    }
    public PlayerTradeBeaconMenu(int id, Inventory inventory, PlayerTradePointAuxiliaryBlockEntity beacon) {
        this(id, inventory, beacon, beacon.getBlockPos(), beacon.markerName());
    }
    private PlayerTradeBeaconMenu(int id, Inventory inventory, PlayerTradePointAuxiliaryBlockEntity beacon,
                                   BlockPos pos, String name) {
        super(ModMenus.PLAYER_TRADE_BEACON.get(), id);
        this.viewer = inventory.player;
        this.pos = pos.immutable();
        this.beacon = beacon;
        this.initialName = TradeMapMarkerNames.normalizeName(name);
        this.openedCoreId = beacon == null ? null : beacon.tradePointId();
    }
    public BlockPos blockPos() { return pos; }
    public String initialName() { return initialName; }

    @Override public boolean stillValid(Player player) {
        if (player != viewer) return false;
        if (player.level().isClientSide) return true;
        return player instanceof ServerPlayer serverPlayer
            && beacon != null
            && Objects.equals(openedCoreId, beacon.tradePointId())
            && PlayerTradeStationBinding.canAccessManagement(serverPlayer, beacon);
    }
    @Override public List<Station> stations() { return stations; }
    @Override public UUID boundStation() { return bound; }
    @Override public void acceptStations(List<Station> stations, UUID bound) {
        if (viewer.level().isClientSide) { this.stations = List.copyOf(stations); this.bound = bound; }
    }
    @Override public void bind(ServerPlayer player, UUID id) {
        if (!stillValid(player)) return;
        if (PlayerTradeStationBinding.bind(player, beacon, id)) {
            // This menu can keep its draft after its own binding change.
            openedCoreId = beacon.tradePointId();
        } else {
            var core = cn.or15.cargoverse.playertrade.PlayerTradePointSavedData.get(player.serverLevel()).resolve(player.serverLevel(), id);
            String reason = core == null ? "unavailable" : !PlayerTradeStationBinding.canManageStation(player, core) ? "no_permission"
                : !PlayerTradeStationBinding.inRange(core, pos) ? "out_of_range" : "rejected";
            player.displayClientMessage(Component.translatable("screen.cargoverse.terminal_binding." + reason), false);
        }
        lastStations = null;
        broadcastChanges();
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !stillValid(player)) return;
        long now = player.level().getGameTime();
        if (lastStations != null && now < nextStationRefresh) return;
        nextStationRefresh = now + 10;
        var id = beacon.tradePointId();
        List<Station> nearby = new ArrayList<>();
        for (var core : PlayerTradeStationBinding.nearby(player, pos)) {
            if (core.tradePointId().equals(id) || PlayerTradeStationBinding.canManageStation(player, core)) {
                nearby.add(new Station(core.tradePointId(), core.tradePointDisplayName(), core.ownerDisplayName(),
                    (int) Math.sqrt(core.getBlockPos().distSqr(pos))));
            }
        }
        // The current binding must remain removable after the core unloads or the search radius changes.
        if (id != null && nearby.stream().noneMatch(station -> id.equals(station.id()))) {
            if (nearby.size() == PlayerTerminalStationsPacket.MAX_STATIONS) {
                nearby.removeLast();
            }
            nearby.addFirst(new Station(id, beacon.markerName(), "", 0));
        }
        if (lastStations == null || !lastStations.equals(nearby) || !Objects.equals(lastBound, id)) {
            stations = nearby; bound = id; lastStations = nearby; lastBound = id;
            PacketDistributor.sendToPlayer(player, new PlayerTerminalStationsPacket(containerId, nearby, id));
        }
    }
    public boolean saveName(ServerPlayer player, String name) {
        if (!stillValid(player)) return false;
        beacon.updateBeaconBroadcastName(player,name);
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
