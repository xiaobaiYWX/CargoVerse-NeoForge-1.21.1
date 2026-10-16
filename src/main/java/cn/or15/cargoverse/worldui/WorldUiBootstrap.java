package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineWorldUi;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.test.InstrumentTestWorldUi;

/** Single common-side registration point for every gameplay World UI definition and action. */
public final class WorldUiBootstrap {
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        ProductionLineTerminalWorldUi.bootstrap();
        TradePointInformationCabinetWorldUi.bootstrap();
        WarehouseInformationCabinetWorldUi.bootstrap();
        ContainerLoaderWorldUi.bootstrap();
        CargoUnloaderWorldUi.bootstrap();
        PlayerCargoTerminalWorldUi.bootstrap();
        PlayerTradePointWorldUi.bootstrap();
        PlayerWarehouseTerminalWorldUi.bootstrap();
        PlayerTradeBeaconWorldUi.bootstrap();
        PlayerWarehouseInformationCabinetWorldUi.bootstrap();
        CargoManufacturingPlatformWorldUi.bootstrap();
        ItemVendingMachineWorldUi.bootstrap();
        LicenseRegistrationTerminalWorldUi.bootstrap();
        InstrumentTestWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.test.VehicleInstrumentTestWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.vehicle.VehicleInstrumentWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.vehicle.VehicleLoadMeterWorldUi.bootstrap();
        registered = true;
    }

    private WorldUiBootstrap() {
    }
}
