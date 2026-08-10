package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.CargoPricePreview;

/** List-row models owned by the cargo spawner UI. */
final class CargoSpawnerListItems {
    private CargoSpawnerListItems() {}

    record TaskListEntry(String saleSlotKey, String cargoDefinitionId, String title,
                         CargoPricePreview pricePreview, int weight, int remainingStock)
        implements CargoConfigPreviewPanel.Item {
        TaskListEntry withRemainingStock(int stock) {
            return new TaskListEntry(saleSlotKey, cargoDefinitionId, title, pricePreview, weight, stock);
        }
    }
}
