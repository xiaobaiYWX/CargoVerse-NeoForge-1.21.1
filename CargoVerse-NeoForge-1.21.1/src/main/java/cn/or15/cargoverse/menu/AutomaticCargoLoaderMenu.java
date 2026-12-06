package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.network.PlayerTradeGoodsSnapshotPacket;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.AutomaticCargoLoading;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** A local machine settings editor backed by the stock reachable through the tunnel network. */
public final class AutomaticCargoLoaderMenu extends AbstractContainerMenu {
    private final Player viewer;
    private final BlockPos pos;
    private final AutomaticCargoMachineBlockEntity machine;
    private final String selected;
    private final boolean fixed;
    private final int amount;
    private final PlayerTradeVaultInventory items = new PlayerTradeVaultInventory();
    private final PlayerTradeFluidInventory fluids = new PlayerTradeFluidInventory();
    private final PlayerTradeLivingInventory living = new PlayerTradeLivingInventory();
    private final EnumMap<PlayerWarehouseType, List<PlayerWarehouseRow>> offered = new EnumMap<>(PlayerWarehouseType.class);
    private PlayerWarehouseType type;
    private List<PlayerWarehouseRow> rows = List.of();
    private long nextRefresh;
    private boolean received, connected;

    public AutomaticCargoLoaderMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory.player, buffer.readBlockPos(), buffer.readUtf(256),
            buffer.readEnum(PlayerWarehouseType.class), buffer.readBoolean(), buffer.readVarInt());
    }

    private AutomaticCargoLoaderMenu(int id, Player viewer, BlockPos pos, String selected, PlayerWarehouseType type,
                                     boolean fixed, int amount) {
        super(ModMenus.AUTOMATIC_CARGO_LOADER.get(), id);
        this.viewer = viewer;
        this.pos = pos;
        this.machine = viewer.level().getBlockEntity(pos) instanceof AutomaticCargoMachineBlockEntity device ? device : null;
        this.selected = selected;
        this.type = type;
        this.fixed = fixed;
        this.amount = amount;
    }

    public static void open(ServerPlayer player, AutomaticCargoMachineBlockEntity machine, Component title) {
        var settings = machine.loadingSettings();
        var pos = machine.getBlockPos();
        var cargo = settings.cargo();
        String selected = cargo == null ? "" : cargo.key().toString();
        var type = cargo == null ? PlayerWarehouseType.SOLID : PlayerWarehouseType.require(cargo.kind().id());
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
            new AutomaticCargoLoaderMenu(id, user, pos, selected, type, settings.fixed(), settings.amount()), title), buffer -> {
                buffer.writeBlockPos(pos);
                buffer.writeUtf(selected, 256);
                buffer.writeEnum(type);
                buffer.writeBoolean(settings.fixed());
                buffer.writeVarInt(settings.amount());
            });
    }

    public String selected() { return selected; }
    public boolean fixed() { return fixed; }
    public int amount() { return amount; }
    public PlayerWarehouseType warehouseType() { return type; }
    public List<PlayerWarehouseRow> rows() { return rows; }
    public boolean received() { return received; }
    public boolean connected() { return connected; }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && stillValid(player) && player.level().getGameTime() >= nextRefresh)
            refresh(player);
    }

    private void refresh(ServerPlayer player) {
        var level = player.serverLevel();
        nextRefresh = level.getGameTime() + 20;
        var stock = switch (type) {
            case SOLID -> items.snapshot(level, pos, true).stream().map(PlayerWarehouseRow::fromListing).toList();
            case LIQUID -> fluids.snapshot(level, pos, true);
            case LIVING -> living.snapshot(level, PlayerTradeStorageAccess.enclosures(level, pos, true).stream()
                .map(PlayerTradeStorageAccess.EnclosureStorage::region).distinct().toList());
        };
        var visible = stock.stream().filter(row -> row.units() > 0 && row.cargoGoodId().length() <= 256).toList();
        offered.put(type, visible);
        boolean available = !visible.isEmpty() || !PlayerTradeStorageAccess.resolve(level, pos, type, true).isEmpty();
        if (!received || connected != available || !rows.equals(visible)) {
            acceptSnapshot(visible, type, available ? type.bit() : 0);
            PacketDistributor.sendToPlayer(player, new PlayerTradeGoodsSnapshotPacket(containerId, rows, type, available ? type.bit() : 0));
        }
    }

    public void acceptSnapshot(List<PlayerWarehouseRow> rows, PlayerWarehouseType type, int connections) {
        this.rows = rows;
        this.type = type;
        connected = type.connected(connections);
        received = true;
    }

    @Override public boolean clickMenuButton(Player player, int index) {
        var types = PlayerWarehouseType.values();
        if (!(player instanceof ServerPlayer server) || !stillValid(player) || index < 0 || index >= types.length) return false;
        if (type != types[index]) {
            type = types[index];
            received = false;
            refresh(server);
        }
        return true;
    }

    public void apply(ServerPlayer player, String key, boolean fixed, int amount) {
        if (!stillValid(player) || amount < 1 || amount > AutomaticCargoMachineBlockEntity.MAX_AMOUNT) return;
        var current = machine.loadingSettings().cargo();
        var cargo = !key.isEmpty() && current != null && current.key().toString().equals(key) ? current : null;
        if (cargo == null) for (var category : offered.entrySet()) {
            if (category.getValue().stream().anyMatch(row -> row.cargoGoodId().equals(key))) {
                cargo = AutomaticCargoLoading.resolve(key, category.getKey());
                break;
            }
        }
        if (cargo == null) return;
        machine.configureLoading(new AutomaticCargoLoading.Settings(cargo, fixed, amount));
        player.closeContainer();
    }

    @Override public boolean stillValid(Player player) {
        return player == viewer && (!(player instanceof ServerPlayer server)
            || machine != null && player.level().getBlockEntity(pos) == machine && machine.isLoading() && machine.canConfigure(server));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
