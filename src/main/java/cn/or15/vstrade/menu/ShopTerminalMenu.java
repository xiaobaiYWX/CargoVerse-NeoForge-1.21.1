package cn.or15.vstrade.menu;

import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.shop.ShopDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ShopTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String shopDefinitionId;
    private final List<CommodityEntry> commodities;
    private final boolean adminMode;

    public ShopTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(256), readCommodities(buf), buf.readBoolean());
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", List.of(), false);
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String shopDefinitionId, List<CommodityEntry> commodities) {
        this(containerId, inventory, blockPos, shopDefinitionId, commodities, false);
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String shopDefinitionId, List<CommodityEntry> commodities, boolean adminMode) {
        super(ModMenus.SHOP_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.shopDefinitionId = shopDefinitionId == null ? "" : shopDefinitionId;
        this.commodities = commodities == null ? List.of() : List.copyOf(commodities);
        this.adminMode = adminMode;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    public String getShopDefinitionId() {
        return this.shopDefinitionId;
    }

    public List<CommodityEntry> getCommodities() {
        return this.commodities;
    }

    public boolean isAdminMode() {
        return this.adminMode;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    public static void writeSnapshot(FriendlyByteBuf buf, BlockPos blockPos, String shopDefinitionId, ShopDefinition definition, boolean adminMode) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(shopDefinitionId == null ? "" : shopDefinitionId, 256);
        List<CommodityEntry> entries = definition == null ? List.of() : definition.commodities().stream()
            .limit(Math.max(0, definition.listCount()))
            .map(CommodityEntry::fromCommodity)
            .toList();
        writeCommodities(buf, entries);
        buf.writeBoolean(adminMode);
    }

    private static void writeCommodities(FriendlyByteBuf buf, List<CommodityEntry> commodities) {
        List<CommodityEntry> safe = commodities == null ? List.of() : commodities;
        buf.writeVarInt(safe.size());
        for (CommodityEntry entry : safe) {
            buf.writeUtf(entry.itemId(), 128);
            buf.writeVarInt(Math.max(1, entry.count()));
            buf.writeVarInt(Math.max(0, entry.price()));
            buf.writeUtf(entry.currencyId(), 128);
            buf.writeUtf(entry.requiredLicense(), 16);
            buf.writeVarInt(Math.max(0, entry.maxPurchase()));
            buf.writeVarInt(Math.max(1, entry.weight()));
        }
    }

    private static List<CommodityEntry> readCommodities(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        List<CommodityEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new CommodityEntry(
                buf.readUtf(128),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readUtf(128),
                buf.readUtf(16),
                buf.readVarInt(),
                buf.readVarInt()
            ));
        }
        return entries;
    }

    public record CommodityEntry(
        String itemId,
        int count,
        int price,
        String currencyId,
        String requiredLicense,
        int maxPurchase,
        int weight
    ) {
        static CommodityEntry fromCommodity(ShopDefinition.Commodity commodity) {
            return new CommodityEntry(
                commodity.itemId(),
                commodity.count(),
                commodity.price(),
                commodity.currencyId(),
                commodity.requiredLicense(),
                commodity.maxPurchase(),
                commodity.weight()
            );
        }
    }
}
