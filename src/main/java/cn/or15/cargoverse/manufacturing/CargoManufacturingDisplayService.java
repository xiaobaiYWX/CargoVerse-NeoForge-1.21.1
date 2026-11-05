package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;

import net.minecraft.server.level.ServerLevel;

/** Projects one server-authoritative manufacturing offer onto terminal instruments. */
public final class CargoManufacturingDisplayService {

    private CargoManufacturingDisplayService() {}

    public static CargoManufacturingPlatformDisplaySnapshot project(
            ServerLevel level,
            CargoManufacturingOfferService.Offer offer,
            int recipeIndex,
            int recipeCount) {
        if (level == null || offer == null) return CargoManufacturingPlatformDisplaySnapshot.EMPTY;
        var container = offer.container().container();
        var snapshot =
                new CargoManufacturingPlatformDisplaySnapshot(
                        recipeIndex,
                        recipeCount,
                        offer.container().displayName(),
                        offer.container().description(),
                        container.allowedCargoClasses().stream().map(CargoClass::id).toList(),
                        offer.container().stats().capacity(),
                        offer.container().stats().emptyMass(),
                        container.dispatchPoints(),
                        offer.price(),
                        CurrencyService.displayAbbreviation(offer.currencyId()),
                        cn.or15.cargoverse.cargo.transport.model.TransportLabels.capabilities(
                                container.transportCapabilities(), false),
                        CargoStructurePreviewSnapshot.readTemplate(level, container.template()));
        return snapshot;
    }
}
