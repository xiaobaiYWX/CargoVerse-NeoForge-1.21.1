package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.shop.ShopDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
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
    private final String tradePointId;
    private final List<CommodityEntry> commodities;
    private final boolean adminMode;
    private final String licenseLevel;

    public ShopTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(256), buf.readUtf(64), readCommodities(buf), buf.readBoolean(), buf.readUtf(16));
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", "", List.of(), false, "S");
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String shopDefinitionId, List<CommodityEntry> commodities) {
        this(containerId, inventory, blockPos, shopDefinitionId, "", commodities, false, "S");
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String shopDefinitionId, List<CommodityEntry> commodities, boolean adminMode) {
        this(containerId, inventory, blockPos, shopDefinitionId, "", commodities, adminMode, "S");
    }

    public ShopTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String shopDefinitionId, String tradePointId, List<CommodityEntry> commodities, boolean adminMode, String licenseLevel) {
        super(ModMenus.SHOP_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.shopDefinitionId = shopDefinitionId == null ? "" : shopDefinitionId;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.commodities = commodities == null ? List.of() : List.copyOf(commodities);
        this.adminMode = adminMode;
        this.licenseLevel = licenseLevel == null ? "S" : licenseLevel;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    public String getShopDefinitionId() {
        return this.shopDefinitionId;
    }

    public String getTradePointId() {
        return this.tradePointId;
    }

    public List<CommodityEntry> getCommodities() {
        return this.commodities;
    }

    public boolean isAdminMode() {
        return this.adminMode;
    }

    public String getLicenseLevel() {
        return this.licenseLevel;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    public static void writeSnapshot(FriendlyByteBuf buf, BlockPos blockPos, String shopDefinitionId, String tradePointId, ShopDefinition definition, List<String> visibleCommodityIds, boolean adminMode, String licenseLevel, java.util.function.IntUnaryOperator stockRemainingProvider, java.util.function.IntUnaryOperator priceProvider) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(shopDefinitionId == null ? "" : shopDefinitionId, 256);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        List<CommodityEntry> entries = new ArrayList<>();
        if (definition != null) {
            List<String> ids = visibleCommodityIds == null ? List.of() : visibleCommodityIds;
            for (String id : ids) {
                int index = -1;
                for (int i = 0; i < definition.commodities().size(); i++) if (id.equals(definition.commodities().get(i).id())) { index = i; break; }
                if (index >= 0 && index < definition.commodities().size()) {
                    int stockRemaining = stockRemainingProvider == null ? 0 : stockRemainingProvider.applyAsInt(index);
                    int price = priceProvider == null ? definition.commodities().get(index).price() : priceProvider.applyAsInt(index);
                    entries.add(CommodityEntry.fromCommodity(definition.commodities().get(index), stockRemaining, price));
                }
            }
        }
        writeCommodities(buf, entries);
        buf.writeBoolean(adminMode);
        buf.writeUtf(licenseLevel == null ? "S" : licenseLevel, 16);
    }

    private static void writeCommodities(FriendlyByteBuf buf, List<CommodityEntry> commodities) {
        List<CommodityEntry> safe = commodities == null ? List.of() : commodities;
        buf.writeVarInt(safe.size());
        for (CommodityEntry entry : safe) {
            buf.writeUtf(entry.id(), 128);
            buf.writeUtf(entry.itemId(), 128);
            buf.writeUtf(entry.cargoGood(), 64);
            buf.writeUtf(entry.displayName(), 128);
            buf.writeVarInt(Math.max(1, entry.count()));
            buf.writeVarInt(Math.max(1, entry.cargoUnits()));
            buf.writeVarInt(Math.max(0, entry.price()));
            buf.writeUtf(entry.currencyId(), 128);
            buf.writeUtf(entry.requiredLicense(), 16);
            buf.writeDouble(Math.max(0.0D, entry.requiredProsperity()));
            buf.writeVarInt(Math.max(1, entry.weight()));
            buf.writeVarInt(Math.max(0, entry.stockRemaining()));
        }
    }

    private static List<CommodityEntry> readCommodities(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        List<CommodityEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new CommodityEntry(
                buf.readUtf(128),
                buf.readUtf(128),
                buf.readUtf(64),
                buf.readUtf(128),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readUtf(128),
                buf.readUtf(16),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readVarInt()
            ));
        }
        return entries;
    }

    public record CommodityEntry(
        String id,
        String itemId,
        String cargoGood,
        String displayName,
        int count,
        int cargoUnits,
        int price,
        String currencyId,
        String requiredLicense,
        double requiredProsperity,
        int weight,
        int stockRemaining
    ) {
        static CommodityEntry fromCommodity(ShopDefinition.Commodity commodity, int stockRemaining, int price) {
            return new CommodityEntry(
                commodity.id(),
                commodity.itemId(),
                commodity.cargoGood(),
                commodity.displayName(),
                commodity.count(),
                commodity.cargoUnits(),
                price,
                CurrencyService.displayName(commodity.currencyId()),
                commodity.requiredLicense(),
                commodity.requiredProsperity(),
                commodity.weight(),
                stockRemaining
            );
        }
    }
}
