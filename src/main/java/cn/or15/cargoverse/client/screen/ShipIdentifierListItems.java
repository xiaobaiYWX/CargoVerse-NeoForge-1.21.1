package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.menu.CargoPricePreview;

/** List-row models owned by the ship identifier UI. */
final class ShipIdentifierListItems {
    private ShipIdentifierListItems() {}

    record PreviewEntry(long shipId, String cargoDefinitionId, String cargoType, String cargoLevel,
                        String title, double mass, CargoInstanceSnapshot snapshot,
                        CargoPricePreview pricePreview) {
        boolean isAvailable() {
            return shipId > 0L && (pricePreview == null || pricePreview.available());
        }
    }

    record TaskListEntry(String cargoDefinitionId, String title)
        implements CargoConfigPreviewPanel.Item {}
    record PriceMultiplierEntry(String cargoType, String multiplier) {}
}
