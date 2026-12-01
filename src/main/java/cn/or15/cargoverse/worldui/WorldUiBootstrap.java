package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;

/** Single common-side registration point for every gameplay World UI definition and action. */
public final class WorldUiBootstrap {
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        TradePointInformationCabinetWorldUi.bootstrap();
        WarehouseInformationCabinetWorldUi.bootstrap();
        ContainerLoaderWorldUi.bootstrap();
        CargoUnloaderWorldUi.bootstrap();
        PlayerCargoTerminalWorldUi.bootstrap();
        PlayerTradePointWorldUi.bootstrap();
        PlayerTradeBeaconWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.terminal.EnclosureCoreWorldUi.bootstrap();
        CargoManufacturingPlatformWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.terminal.CargoBuilderWorldUi.bootstrap();
        LicenseRegistrationTerminalWorldUi.bootstrap();
        cn.or15.cargoverse.worldui.vehicle.VehicleInstrumentWorldUi.bootstrap();
        registered = true;
    }

    private WorldUiBootstrap() {
    }
}
