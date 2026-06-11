package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.menu.ShipSensorMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IForgeMenuType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.ForgeRegistries;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(ForgeRegistries.MENU_TYPES, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<MenuType<ShipSensorMenu>> SHIP_SENSOR =
        MENUS.register("ship_sensor", () -> IForgeMenuType.create(ShipSensorMenu::new));

    public static final RegistryObject<MenuType<ShipIdentifierMenu>> SHIP_IDENTIFIER_MENU =
        MENUS.register("ship_identifier_menu", () -> IForgeMenuType.create(ShipIdentifierMenu::new));

    public static final RegistryObject<MenuType<CargoSpawnerMenu>> CARGO_SPAWNER =
        MENUS.register("cargo_spawner", () -> IForgeMenuType.create(CargoSpawnerMenu::new));

    private ModMenus() {
    }
}
