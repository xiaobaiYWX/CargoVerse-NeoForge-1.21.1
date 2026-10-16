package cn.or15.cargoverse.client;

import cn.or15.cargoverse.client.renderer.ProductionLineTerminalRenderer;
import cn.or15.cargoverse.client.renderer.ContainerLoaderRenderer;
import cn.or15.cargoverse.client.renderer.CargoUnloaderRenderer;
import cn.or15.cargoverse.client.renderer.InstrumentTestRenderer;
import cn.or15.cargoverse.client.renderer.TradePointInformationCabinetRenderer;
import cn.or15.cargoverse.client.renderer.WarehouseInformationCabinetRenderer;
import cn.or15.cargoverse.client.renderer.CargoManufacturingPlatformRenderer;
import cn.or15.cargoverse.client.renderer.ItemVendingMachineRenderer;
import cn.or15.cargoverse.client.renderer.LicenseRegistrationTerminalRenderer;
import cn.or15.cargoverse.client.renderer.PlayerCargoTerminalRenderer;
import cn.or15.cargoverse.client.renderer.PlayerTradePointRenderer;
import cn.or15.cargoverse.client.renderer.PlayerTradePointAuxiliaryRenderer;
import cn.or15.cargoverse.worldui.WorldUiBootstrap;

/** Single client-side integration point for every World UI canvas renderer. */
public final class WorldUiClientBootstrap {
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiBootstrap.bootstrap();
        ProductionLineTerminalRenderer.registerWorldUiRenderer();
        TradePointInformationCabinetRenderer.registerWorldUiRenderer();
        WarehouseInformationCabinetRenderer.registerWorldUiRenderer();
        ContainerLoaderRenderer.registerWorldUiRenderer();
        CargoUnloaderRenderer.registerWorldUiRenderer();
        PlayerCargoTerminalRenderer.registerWorldUiRenderers();
        PlayerTradePointRenderer.registerWorldUiRenderer();
        PlayerTradePointAuxiliaryRenderer.registerWorldUiRenderer();
        CargoManufacturingPlatformRenderer.registerWorldUiRenderer();
        ItemVendingMachineRenderer.registerWorldUiRenderer();
        InstrumentTestRenderer.registerWorldUiRenderer();
        cn.or15.cargoverse.client.renderer.VehicleInstrumentTestRenderer.registerWorldUiRenderer();
        cn.or15.cargoverse.client.renderer.VehicleInstrumentRenderer.registerWorldUiRenderer();
        LicenseRegistrationTerminalRenderer.registerWorldUiRenderer();
        registered = true;
    }

    private WorldUiClientBootstrap() {
    }
}
