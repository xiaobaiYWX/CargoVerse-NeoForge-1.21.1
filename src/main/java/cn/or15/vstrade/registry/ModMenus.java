package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.menu.ShipSensorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<ShipSensorMenu>> SHIP_SENSOR =
        MENUS.register("ship_sensor", () -> IMenuTypeExtension.create(ShipSensorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ShipIdentifierMenu>> SELL_TERMINAL =
        MENUS.register("sell_terminal_menu", () -> IMenuTypeExtension.create(ShipIdentifierMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CargoSpawnerMenu>> BUY_TERMINAL =
        MENUS.register("buy_terminal", () -> IMenuTypeExtension.create(CargoSpawnerMenu::new));

    private ModMenus() {
    }
}

