package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService.Station;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/** Keeps the station identities fixed for the lifetime of the menu. */
public final class NaturalTradePointBindingMenu extends AbstractContainerMenu {
    public static final int UNBIND = 0;
    private static final int MAX_NAME_LENGTH = 80;
    private final Player viewer;
    private final BlockEntity terminal;
    private final List<Station> stations;
    private final DataSlot selected = DataSlot.standalone();

    public NaturalTradePointBindingMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, null, buffer.readCollection(size -> {
            if (size < 0 || size > TradePointTerminalBindingService.MAX_STATIONS)
                throw new IllegalArgumentException("Invalid natural trade point list size");
            return new ArrayList<Station>(size);
        }, data -> new Station(data.readUtf(TradePointIds.MAX_LENGTH),
            data.readUtf(MAX_NAME_LENGTH), data.readVarInt())));
    }

    public NaturalTradePointBindingMenu(int id, Inventory inventory, BlockEntity terminal, List<Station> stations) {
        super(ModMenus.NATURAL_TRADE_POINT_BINDING.get(), id);
        viewer = inventory.player;
        this.terminal = terminal;
        this.stations = List.copyOf(stations);
        addDataSlot(selected);
        refreshSelection();
    }

    public static void open(ServerPlayer player, BlockEntity terminal) {
        var stations = TradePointTerminalBindingService.nearby(player.serverLevel(), terminal);
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
            new NaturalTradePointBindingMenu(id, inventory, terminal, stations),
            Component.translatable("screen.cargoverse.natural_trade_point_binding.title")), buffer ->
            buffer.writeCollection(stations, (data, station) -> {
                String name = station.name();
                data.writeUtf(station.id(), TradePointIds.MAX_LENGTH);
                data.writeUtf(name.substring(0, Math.min(name.length(), MAX_NAME_LENGTH)), MAX_NAME_LENGTH);
                data.writeVarInt(station.distanceSquared());
            }));
    }

    public List<Station> stations() { return stations; }

    /** Zero is unbound, and -1 means the current anchor is outside this menu's list. */
    public int selectedButton() { return selected.get(); }

    @Override public boolean stillValid(Player player) {
        return player == viewer && (player.level().isClientSide
            || player instanceof ServerPlayer server && TradePointTerminalBindingService.canEdit(server, terminal));
    }

    @Override public void broadcastChanges() {
        refreshSelection();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer server) || !stillValid(server)
            || button < 0 || button > stations.size()) return false;
        String station = button == UNBIND ? "" : stations.get(button - 1).id();
        if (!TradePointTerminalBindingService.setBinding(server, terminal, station)) {
            server.displayClientMessage(Component.translatable("message.cargoverse.natural_trade_point_binding.bind_failed"), true);
            return false;
        }
        broadcastChanges();
        return true;
    }

    private void refreshSelection() {
        if (!(terminal instanceof TradePointInstanceBindingTarget target)) return;
        String bound = target.boundTradePointInstanceId();
        if (bound.isBlank()) {
            selected.set(UNBIND);
            return;
        }
        for (int i = 0; i < stations.size(); i++) {
            if (bound.equals(stations.get(i).id())) {
                selected.set(i + 1);
                return;
            }
        }
        selected.set(-1);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
