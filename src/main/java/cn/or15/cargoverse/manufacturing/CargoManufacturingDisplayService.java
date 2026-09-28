package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Projects one server-authoritative manufacturing offer onto terminal instruments. */
public final class CargoManufacturingDisplayService {
    public static final int MATERIAL_ROWS_PER_PAGE = 3;

    private CargoManufacturingDisplayService() {
    }

    public static Projection project(ServerLevel level,
                                     CargoManufacturingOfferService.Offer offer,
                                     int recipeIndex,
                                     int recipeCount,
                                     int requestedMaterialPage) {
        if (level == null || offer == null) return Projection.EMPTY;
        var recipe = offer.recipe();
        var container = offer.container().container();
        int pageCount = Math.max(1, (recipe.itemCosts().size()
            + MATERIAL_ROWS_PER_PAGE - 1) / MATERIAL_ROWS_PER_PAGE);
        int materialPage = Math.min(Math.max(0, requestedMaterialPage),
            pageCount - 1);
        List<CargoManufacturingPlatformDisplaySnapshot.MaterialRow> rows =
            materialRows(recipe, materialPage);
        var snapshot = new CargoManufacturingPlatformDisplaySnapshot(
            recipeIndex, recipeCount, offer.container().displayName(),
            offer.container().description(), container.allowedCargoClasses().stream()
                .map(CargoClass::id).toList(), offer.container().stats().capacity(),
            offer.container().stats().maxDurability(),
            offer.container().stats().emptyMass(), container.dispatchPoints(),
            offer.price(), CurrencyService.displayAbbreviation(offer.currencyId()),
            materialPage, pageCount, rows,
            container.specialDesigns().stream().sorted()
                .map(ResourceLocation::toString).toList(),
            CargoStructurePreviewSnapshot.readTemplate(level, container.template()));
        return new Projection(materialPage, snapshot);
    }

    private static List<CargoManufacturingPlatformDisplaySnapshot.MaterialRow>
    materialRows(CargoManufacturingPlatformDefinition.Recipe recipe,
                 int page) {
        List<CargoManufacturingPlatformDisplaySnapshot.MaterialRow> rows =
            new ArrayList<>();
        int start = page * MATERIAL_ROWS_PER_PAGE;
        int end = Math.min(start + MATERIAL_ROWS_PER_PAGE,
            recipe.itemCosts().size());
        for (int index = start; index < end; index++) {
            var cost = recipe.itemCosts().get(index);
            ResourceLocation representative = cost.ingredient().representative();
            var item = BuiltInRegistries.ITEM.get(representative);
            String label = item == Items.AIR
                ? cost.ingredient().displayLabel()
                : item.getDescription().getString();
            rows.add(new CargoManufacturingPlatformDisplaySnapshot.MaterialRow(
                label, representative.toString(), cost.count()));
        }
        return List.copyOf(rows);
    }

    public record Projection(int materialPage,
                             CargoManufacturingPlatformDisplaySnapshot snapshot) {
        private static final Projection EMPTY = new Projection(0,
            CargoManufacturingPlatformDisplaySnapshot.EMPTY);

        public Projection {
            materialPage = Math.max(0, materialPage);
            snapshot = snapshot == null
                ? CargoManufacturingPlatformDisplaySnapshot.EMPTY : snapshot;
        }
    }
}
