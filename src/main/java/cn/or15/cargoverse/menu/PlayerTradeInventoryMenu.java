package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Owner-only inventory and price configuration for a player trade point. */
public final class PlayerTradeInventoryMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 9;
    public static final int PREVIOUS = 0, NEXT = 1,
        TOGGLE_PURCHASE = 2, TOGGLE_SALE = 3,
        PURCHASE_MINUS = 4, PURCHASE_PLUS = 5,
        SALE_MINUS = 6, SALE_PLUS = 7,
        CAPACITY_MINUS = 8, CAPACITY_PLUS = 9;
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity terminal;
    private final ContainerData data;
    private int selectedIndex;

    public PlayerTradeInventoryMenu(int id, Inventory inventory,
                                    FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }

    private PlayerTradeInventoryMenu(int id, Inventory inventory,
                                     BlockPos pos) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity found
            ? found : null, pos, new SimpleContainerData(DATA_COUNT));
    }

    public PlayerTradeInventoryMenu(int id, Inventory inventory,
        PlayerTradePointAuxiliaryBlockEntity terminal) {
        this(id, inventory, terminal, terminal.getBlockPos(), null);
    }

    private PlayerTradeInventoryMenu(int id, Inventory inventory,
        PlayerTradePointAuxiliaryBlockEntity terminal, BlockPos pos,
        ContainerData clientData) {
        super(ModMenus.PLAYER_TRADE_INVENTORY.get(), id);
        this.terminal = terminal;
        this.pos = pos.immutable();
        this.data = clientData == null ? serverData(inventory.player)
            : clientData;
        addDataSlots(this.data);
    }

    private ContainerData serverData(Player player) {
        return new ContainerData() {
            @Override public int get(int index) {
                var good = selectedGood();
                var core = terminal == null ? null : terminal.core();
                PlayerTradeListing listing = good == null || core == null
                    ? null : core.listing(good.id().toString());
                return switch (index) {
                    case 0 -> selectedIndex;
                    case 1 -> PlayerTradeGoodCatalog.goods().size();
                    case 2 -> listing == null ? 0 : listing.units();
                    case 3 -> listing == null
                        ? PlayerTradeListing.DEFAULT_CAPACITY
                        : listing.capacity();
                    case 4 -> listing == null ? 1000
                        : (int)Math.round(listing.averageIntegrity() * 1000.0D);
                    case 5 -> listing == null
                        ? good == null ? 0 : good.baseValue()
                        : listing.purchasePrice();
                    case 6 -> listing == null
                        ? good == null ? 0 : good.baseValue()
                        : listing.salePrice();
                    case 7 -> (listing != null && listing.purchasesEnabled()
                        ? 1 : 0) | (listing != null && listing.salesEnabled()
                        ? 2 : 0);
                    case 8 -> good == null ? 0 : good.baseValue();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {
                if (index == 0) selectedIndex = value;
            }
            @Override public int getCount() { return DATA_COUNT; }
        };
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        var core = terminal == null ? null : terminal.core();
        if (core == null || !core.isOwner(player)) return false;
        int count = PlayerTradeGoodCatalog.goods().size();
        if (count == 0) return false;
        if (id == PREVIOUS || id == NEXT) {
            selectedIndex = Math.floorMod(selectedIndex
                + (id == NEXT ? 1 : -1), count);
            broadcastChanges();
            return true;
        }
        var good = selectedGood();
        if (good == null) return false;
        PlayerTradeListing listing = core.listingOrCreate(
            good.id().toString(), good.baseValue());
        int capacity = listing.capacity();
        int purchasePrice = listing.purchasePrice();
        int salePrice = listing.salePrice();
        boolean purchases = listing.purchasesEnabled();
        boolean sales = listing.salesEnabled();
        switch (id) {
            case TOGGLE_PURCHASE -> purchases = !purchases;
            case TOGGLE_SALE -> sales = !sales;
            case PURCHASE_MINUS -> purchasePrice = Math.max(0,
                purchasePrice - 1);
            case PURCHASE_PLUS -> purchasePrice = Math.min(1_000_000,
                purchasePrice + 1);
            case SALE_MINUS -> salePrice = Math.max(0, salePrice - 1);
            case SALE_PLUS -> salePrice = Math.min(1_000_000, salePrice + 1);
            case CAPACITY_MINUS -> capacity = Math.max(listing.units(),
                Math.max(1, capacity - 100));
            case CAPACITY_PLUS -> capacity = Math.min(1_000_000,
                capacity + 100);
            default -> { return false; }
        }
        core.putListing(listing.withConfiguration(capacity, purchasePrice,
            salePrice, purchases, sales));
        return true;
    }

    public int data(int index) { return data.get(index); }
    public String selectedGoodName() {
        var good = PlayerTradeGoodCatalog.at(data.get(0));
        return good == null ? "-" : good.displayName();
    }
    private cn.or15.cargoverse.cargo.data.CargoGoodDefinition selectedGood() {
        return PlayerTradeGoodCatalog.at(selectedIndex);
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
