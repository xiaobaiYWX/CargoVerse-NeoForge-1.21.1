package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Projects one server-authoritative manufacturing offer onto terminal instruments. */
public final class CargoManufacturingDisplayService {
    public static final int STOCK_ROWS_PER_PAGE = 3;

    private CargoManufacturingDisplayService() {
    }

    public static Projection project(ServerLevel level,
                                     CargoManufacturingOfferService.Offer offer,
                                     int recipeIndex,
                                     int recipeCount,
                                     int requestedStockPage,
                                     CargoManufacturingStockSnapshot stock) {
        if (level == null || offer == null) return Projection.EMPTY;
        stock = stock == null ? CargoManufacturingStockSnapshot.EMPTY : stock;
        var recipe = offer.recipe();
        var container = offer.container().container();
        int pageCount = Math.max(1, (recipe.stockCosts().size()
            + STOCK_ROWS_PER_PAGE - 1) / STOCK_ROWS_PER_PAGE);
        int stockPage = Math.min(Math.max(0, requestedStockPage), pageCount - 1);
        var assessment = CargoManufacturingMaterialMatcher.assess(recipe,
            CargoDataReloadListener.INSTANCE.get(), stock.amounts());
        List<CargoManufacturingPlatformDisplaySnapshot.StockRow> rows =
            stockRows(recipe, assessment, stockPage);
        var snapshot = new CargoManufacturingPlatformDisplaySnapshot(
            recipeIndex, recipeCount, offer.container().displayName(),
            offer.container().description(), container.allowedCargoClasses().stream()
                .map(CargoClass::id).toList(), offer.container().stats().capacity(),
            offer.container().stats().maxDurability(),
            offer.container().stats().emptyMass(), container.dispatchPoints(),
            offer.price(), CurrencyService.displayAbbreviation(offer.currencyId()),
            stockPage, pageCount, rows,
            container.specialDesigns().stream().sorted()
                .map(ResourceLocation::toString).toList(),
            CargoStructurePreviewSnapshot.readTemplate(level, container.template()));
        return new Projection(stockPage, snapshot);
    }

    private static List<CargoManufacturingPlatformDisplaySnapshot.StockRow>
    stockRows(CargoManufacturingPlatformDefinition.Recipe recipe,
              CargoManufacturingMaterialMatcher.StockAssessment assessment,
              int page) {
        List<CargoManufacturingPlatformDisplaySnapshot.StockRow> rows =
            new ArrayList<>();
        int start = page * STOCK_ROWS_PER_PAGE;
        int end = Math.min(start + STOCK_ROWS_PER_PAGE,
            recipe.stockCosts().size());
        for (int index = start; index < end; index++) {
            var matches = assessment.costs().get(index).matches();
            if (matches.isEmpty()) continue;
            var selected = matches.getFirst();
            rows.add(new CargoManufacturingPlatformDisplaySnapshot.StockRow(
                selected.displayName(), selected.id().toString(),
                recipe.stockCosts().get(index).amount(),
                assessment.costs().get(index).sufficient()));
        }
        return List.copyOf(rows);
    }

    public record Projection(int stockPage,
                             CargoManufacturingPlatformDisplaySnapshot snapshot) {
        private static final Projection EMPTY = new Projection(0,
            CargoManufacturingPlatformDisplaySnapshot.EMPTY);

        public Projection {
            stockPage = Math.max(0, stockPage);
            snapshot = snapshot == null
                ? CargoManufacturingPlatformDisplaySnapshot.EMPTY : snapshot;
        }
    }
}
