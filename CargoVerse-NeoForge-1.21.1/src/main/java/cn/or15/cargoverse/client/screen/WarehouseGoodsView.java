package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import cn.or15.cargoverse.client.gui.FluidWarehouseIcon;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.LivingWarehouseIcon;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Pure grid query: stocked variants plus sold-out sale offers; local search never changes any server quotation. */
public final class WarehouseGoodsView {
    public enum Sort { NAME, QUANTITY, PRICE }
    private WarehouseGoodsView() {}
    static String name(PlayerWarehouseType type, PlayerWarehouseRow row) {
        if (type == PlayerWarehouseType.LIVING) return LivingWarehouseIcon.name(row.cargoGoodId()).getString();
        if (row.cargoGoodId().contains("/variant/") && !row.displayName().isBlank()) return row.displayName();
        return type == PlayerWarehouseType.LIQUID ? FluidWarehouseIcon.sample(row.cargoGoodId()).getHoverName().getString()
            : new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                .get(ItemCargoIcon.itemId(row.cargoGoodId()))).getHoverName().getString();
    }

    static String classification(String key) {
        var type = cn.or15.cargoverse.client.ClientItemCargoClassifications.resolve(ItemCargoIcon.itemId(key));
        return type == null ? "" : type.id() + " " + net.minecraft.network.chat.Component.translatable(type.translationKey()).getString();
    }
    public static List<PlayerWarehouseRow> rows(List<PlayerWarehouseRow> source, String query, Sort sort,
        boolean descending, boolean saleMode, Function<PlayerWarehouseRow, String> name,
        Function<String, String> classification) {
        String trimmed = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        String[] words = trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
        Comparator<PlayerWarehouseRow> order = switch (sort) {
            case NAME -> Comparator.comparing(row -> name.apply(row).toLowerCase(Locale.ROOT));
            case QUANTITY -> Comparator.comparingInt(PlayerWarehouseRow::units);
            case PRICE -> Comparator.comparingInt(row -> saleMode ? row.salePrice() : row.purchasePrice());
        };
        if (descending) order = order.reversed();
        return source.stream().filter(row -> row.units() > 0 || saleMode && row.salesEnabled())
            .filter(row -> {
                if (words.length == 0) return true;
                String searchable = (name.apply(row) + " " + row.cargoGoodId() + " "
                    + classification.apply(row.cargoGoodId())).toLowerCase(Locale.ROOT);
                return Arrays.stream(words).allMatch(searchable::contains);
            }).sorted(order.thenComparing(PlayerWarehouseRow::cargoGoodId)).toList();
    }
}
