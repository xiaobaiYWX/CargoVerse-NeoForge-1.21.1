package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.ShipSensorMenu;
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

    private ModMenus() {
    }
}

