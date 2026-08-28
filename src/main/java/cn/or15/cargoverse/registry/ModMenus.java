package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
import cn.or15.cargoverse.menu.CargoLoadingTerminalMenu;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import cn.or15.cargoverse.menu.ShipSensorMenu;
import cn.or15.cargoverse.menu.ShopTerminalMenu;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<ShipSensorMenu>> SHIP_SENSOR =
        MENUS.register("ship_sensor", () -> IMenuTypeExtension.create(ShipSensorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ShipIdentifierMenu>> SELL_TERMINAL =
        MENUS.register("sell_terminal_menu", () -> IMenuTypeExtension.create(ShipIdentifierMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CargoSpawnerMenu>> CARGO_ASSEMBLY_TERMINAL =
        MENUS.register("cargo_assembly_terminal", () -> IMenuTypeExtension.create(CargoSpawnerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<TradePointTerminalMenu>> TRADE_POINT_TERMINAL =
        MENUS.register("trade_point_terminal", () -> IMenuTypeExtension.create(TradePointTerminalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ShippingTerminalMenu>> SHIPPING_TERMINAL =
        MENUS.register("shipping_terminal", () -> IMenuTypeExtension.create(ShippingTerminalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CargoHandlingTerminalMenu>> CARGO_HANDLING_TERMINAL =
        MENUS.register("cargo_handling_terminal", () -> IMenuTypeExtension.create(CargoHandlingTerminalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CargoLoadingTerminalMenu>> CARGO_LOADING_TERMINAL =
        MENUS.register("cargo_loading_terminal", () -> IMenuTypeExtension.create(CargoLoadingTerminalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ShopTerminalMenu>> SHOP_TERMINAL =
        MENUS.register("shop_terminal", () -> IMenuTypeExtension.create(ShopTerminalMenu::new));

    private ModMenus() {
    }
}

