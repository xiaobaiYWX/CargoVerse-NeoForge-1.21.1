package cn.or15.cargoverse.system;

import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.world.item.CreativeModeTab;

/** 载具仪表系统：载具端信息显示与航行仪表原型。 */
public final class VehicleInstrumentSystem {
    public static void registerGameEvents(net.neoforged.bus.api.IEventBus gameBus) {
        gameBus.register(cn.or15.cargoverse.navigation.NavigationGuideInteractionHandler.class);
    }
    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(ModItems.TRADE_MAP_TABLE.get());
        output.accept(ModItems.MASS_TRIM_BLOCK.get());
        output.accept(ModItems.PLAYER_TRADE_BEACON.get());
        output.accept(ModItems.INSTRUMENT_TEST_BLOCK.get());
        output.accept(ModItems.VEHICLE_INSTRUMENT_TEST_BLOCK.get());
        output.accept(ModItems.VEHICLE_INSTRUMENT_BASE.get());
        output.accept(ModItems.VEHICLE_COMPASS.get());
        output.accept(ModItems.VEHICLE_ATTITUDE_INDICATOR.get());
        output.accept(ModItems.VEHICLE_VERTICAL_SPEED_INDICATOR.get());
        output.accept(ModItems.VEHICLE_TRACK_DEVIATION_INDICATOR.get());
        output.accept(ModItems.VEHICLE_ALTIMETER.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_MPS.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_KPH.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_KNOTS.get());
        output.accept(ModItems.VEHICLE_LOAD_METER.get());
        output.accept(ModItems.VEHICLE_BAROMETER.get());
        output.accept(ModItems.SHIP_VELOCITY.get());
        output.accept(ModItems.NAVIGATION_GUIDE.get());
    }

    private VehicleInstrumentSystem() {
    }
}
