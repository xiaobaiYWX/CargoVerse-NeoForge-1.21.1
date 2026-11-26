package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.menu.NaturalTradePointBindingMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu>>
        AUTOMATIC_CARGO_LOADER = MENUS.register("automatic_cargo_loader", () ->
            IMenuTypeExtension.create(cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.AutomaticCargoUnloaderMenu>>
        AUTOMATIC_CARGO_UNLOADER = MENUS.register("automatic_cargo_unloader", () ->
            IMenuTypeExtension.create(cn.or15.cargoverse.menu.AutomaticCargoUnloaderMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu>> PLAYER_CARGO_ACQUISITION =
        MENUS.register("player_cargo_acquisition", () -> IMenuTypeExtension.create(cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.PlayerCargoSalesMenu>> PLAYER_CARGO_SALES =
        MENUS.register("player_cargo_sales", () -> IMenuTypeExtension.create(cn.or15.cargoverse.menu.PlayerCargoSalesMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.CargoDockingFrequencyMenu>>
        CARGO_DOCKING_FREQUENCY = MENUS.register("cargo_docking_frequency", () ->
            IMenuTypeExtension.create(cn.or15.cargoverse.menu.CargoDockingFrequencyMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PlayerTradeInventoryMenu>>
        PLAYER_TRADE_INVENTORY = MENUS.register("player_trade_inventory", () ->
            IMenuTypeExtension.create(PlayerTradeInventoryMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.PlayerTradeCoreMenu>>
        PLAYER_TRADE_CORE = MENUS.register("player_trade_core", () ->
            IMenuTypeExtension.create(cn.or15.cargoverse.menu.PlayerTradeCoreMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<cn.or15.cargoverse.menu.PlayerTradeBeaconMenu>>
        PLAYER_TRADE_BEACON = MENUS.register("player_trade_beacon", () ->
            IMenuTypeExtension.create(cn.or15.cargoverse.menu.PlayerTradeBeaconMenu::new));

    public static final DeferredHolder<MenuType<?>,MenuType<cn.or15.cargoverse.menu.CargoBuilderMenu>> CARGO_BUILDER=MENUS.register("cargo_builder",()->IMenuTypeExtension.create(cn.or15.cargoverse.menu.CargoBuilderMenu::new));

    public static final DeferredHolder<MenuType<?>,MenuType<cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu>> CARGO_BLUEPRINT_PRINTER=MENUS.register("cargo_blueprint_printer",()->IMenuTypeExtension.create(cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu::new));

    public static final DeferredHolder<MenuType<?>,MenuType<cn.or15.cargoverse.menu.NaturalCargoSalesMenu>> NATURAL_CARGO_SALES=MENUS.register("natural_cargo_sales",()->IMenuTypeExtension.create(cn.or15.cargoverse.menu.NaturalCargoSalesMenu::new));

    public static final DeferredHolder<MenuType<?>,MenuType<cn.or15.cargoverse.menu.NaturalCargoAcquisitionMenu>> NATURAL_CARGO_ACQUISITION=MENUS.register("natural_cargo_acquisition",()->IMenuTypeExtension.create(cn.or15.cargoverse.menu.NaturalCargoAcquisitionMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<NaturalTradePointBindingMenu>> NATURAL_TRADE_POINT_BINDING =
        MENUS.register("natural_trade_point_binding", () -> IMenuTypeExtension.create(NaturalTradePointBindingMenu::new));

    private ModMenus() {
    }
}

