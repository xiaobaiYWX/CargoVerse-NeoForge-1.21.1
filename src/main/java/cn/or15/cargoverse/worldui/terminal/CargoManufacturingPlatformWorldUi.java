package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Model-authored display and packaged-control contract for the manufacturing platform. */
public final class CargoManufacturingPlatformWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("cargo_manufacturing_platform");
    public static final String PAGE = "page_number";
    public static final String NAME = "container_name";
    public static final String CLASS = "cargo_class";
    public static final String DESCRIPTION = "description";
    public static final String CAPACITY = "capacity";
    public static final String DURABILITY = "max_durability";
    public static final String MASS = "empty_mass";
    public static final String DISPATCH = "dispatch_points";
    public static final String STOCK_PAGE = "stock_page";
    public static final String CURRENCY = "currency";
    public static final List<String> STOCK_NAMES = List.of("stock_name_0", "stock_name_1", "stock_name_2");
    public static final List<String> STOCK_ICONS = List.of("stock_icon_0", "stock_icon_1", "stock_icon_2");
    public static final List<String> STOCK_LIGHTS = List.of("stock_light_0", "stock_light_1", "stock_light_2");
    public static final List<String> SPECIAL_DESIGNS = List.of("special_0", "special_1", "special_2", "special_3", "special_4");

    public static final WorldUiButtonInstance PREVIOUS_STOCK = WorldUiButtonComponents.NORMAL.instance("previous_stock", WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT_STOCK = WorldUiButtonComponents.NORMAL.instance("next_stock", WorldUiButtonDirection.RIGHT);
    public static final WorldUiButtonInstance NEXT_RECIPE = WorldUiButtonComponents.NORMAL.instance("next_recipe", WorldUiButtonDirection.DOWN);
    public static final WorldUiButtonInstance PREVIOUS_RECIPE = WorldUiButtonComponents.NORMAL.instance("previous_recipe", WorldUiButtonDirection.UP);
    public static final List<WorldUiButtonInstance> NORMAL_BUTTONS = List.of(PREVIOUS_STOCK, NEXT_STOCK, NEXT_RECIPE, PREVIOUS_RECIPE);
    public static final WorldUiLargeButtonInstance MAKE = WorldUiButtonComponents.LARGE_BUTTON.instance("make", WorldUiLargeButtonColor.GREEN, Component.literal("MAKE"));
    private static final WorldUiButtonSet<CargoManufacturingPlatformBlockEntity> BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        add(surfaces, PAGE, 80, 24); add(surfaces, NAME, 264, 24);
        add(surfaces, CLASS, 128, 96); add(surfaces, DESCRIPTION, 216, 96);
        add(surfaces, CAPACITY, 104, 24); add(surfaces, DURABILITY, 104, 24);
        add(surfaces, MASS, 104, 24); add(surfaces, DISPATCH, 56, 24);
        add(surfaces, STOCK_PAGE, 72, 24); add(surfaces, CURRENCY, 144, 24);
        STOCK_NAMES.forEach(name -> add(surfaces, name, 136, 24));
        STOCK_ICONS.forEach(name -> add(surfaces, name, 32, 32));
        STOCK_LIGHTS.forEach(name -> add(surfaces, name, 32, 8));
        SPECIAL_DESIGNS.forEach(name -> add(surfaces, name, 32, 32));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<CargoManufacturingPlatformBlockEntity> createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID, CargoManufacturingPlatformBlockEntity.class);
        PREVIOUS_STOCK.install(builder, id("cargo_manufacturing_platform/previous_stock"), (c, be) -> result(be.changeMaterialPage(-1)));
        NEXT_STOCK.install(builder, id("cargo_manufacturing_platform/next_stock"), (c, be) -> result(be.changeMaterialPage(1)));
        NEXT_RECIPE.install(builder, id("cargo_manufacturing_platform/next_recipe"), (c, be) -> result(be.changeRecipe(1)));
        PREVIOUS_RECIPE.install(builder, id("cargo_manufacturing_platform/previous_recipe"), (c, be) -> result(be.changeRecipe(-1)));
        MAKE.install(builder, id("cargo_manufacturing_platform/make"), (c, be) -> result(be.makeSelected(c.player())));
        return builder.build();
    }

    private static void add(List<WorldUiSurfaceDefinition> surfaces, String id, int width, int height) {
        surfaces.add(WorldUiSurfaceDefinition.overlay(id, width, height));
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success() : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private CargoManufacturingPlatformWorldUi() {}
}
