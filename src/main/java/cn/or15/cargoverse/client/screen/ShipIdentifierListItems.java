package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.menu.CargoPricePreview;

/** List-row models owned by the ship identifier UI. */
final class ShipIdentifierListItems {
    private ShipIdentifierListItems() {}

    record PreviewEntry(long shipId, String cargoDefinitionId, String cargoGood, String cargoLevel,
                        String title, double mass, CargoDisplaySnapshot snapshot,
                        CargoPricePreview pricePreview) {
        boolean isAvailable() {
            return shipId > 0L && (pricePreview == null || pricePreview.available());
        }
    }

    record TaskListEntry(String cargoDefinitionId, String title) {}
    record PriceMultiplierEntry(String cargoGood, String multiplier) {}
}
