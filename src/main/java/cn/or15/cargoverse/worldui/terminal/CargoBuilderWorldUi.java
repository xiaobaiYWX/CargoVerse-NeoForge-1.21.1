package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.worldui.*;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.*;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Numbered authored bases remain in the body; only control guides are replaced. */
public final class CargoBuilderWorldUi {
    public static final ResourceLocation ID = ResourceLocation.parse("cargoverse:cargo_builder");
    public static final String NAME = "blueprint_name";
    public static final String PRINTING = "printing";
    public static final String MATERIALS = "materials";
    public static final String OBSTRUCTION = "obstruction";
    public static final WorldUiLargeButtonInstance START =
            WorldUiButtonComponents.LARGE_BUTTON.instance(
                    "start", WorldUiLargeButtonColor.GREEN, Component.literal("BUILD"));
    public static final WorldUiLargeButtonInstance OPEN =
            WorldUiButtonComponents.LARGE_BUTTON.instance(
                    "open", WorldUiLargeButtonColor.YELLOW, Component.literal("GUI"));
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        var buttons = WorldUiButtonSet.builder(ID, CargoBuilderBlockEntity.class);
        START.install(
                buttons,
                ResourceLocation.parse("cargoverse:cargo_builder/start"),
                (context, builder) -> result(builder.start(context.player())));
        OPEN.install(
                buttons,
                ResourceLocation.parse("cargoverse:cargo_builder/open"),
                (context, builder) -> result(builder.openMenu(context.player())));
        var controls = buttons.build();
        var surfaces =
                new ArrayList<>(
                        List.of(
                                WorldUiSurfaceDefinition.overlay(NAME, 112, 16),
                                WorldUiSurfaceDefinition.overlay(PRINTING, 40, 8),
                                WorldUiSurfaceDefinition.overlay(MATERIALS, 40, 8),
                                WorldUiSurfaceDefinition.overlay(OBSTRUCTION, 40, 8)));
        surfaces.addAll(controls.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(ID, surfaces));
        controls.register();
        registered = true;
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success() : WorldUiActionResult.rejected();
    }

    private CargoBuilderWorldUi() {}
}
