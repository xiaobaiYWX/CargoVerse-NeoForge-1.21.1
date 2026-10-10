package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** World UI definition for the delivery console's full-width microfiche and controls. */
public final class SpecialOrderDeliveryTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("special_order_delivery_terminal");
    public static final int DISPLAY_WIDTH = 256;
    public static final int DISPLAY_HEIGHT = 136;
    public static final WorldUiButtonInstance PREVIOUS =
        WorldUiButtonComponents.NORMAL.instance("previous", WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT =
        WorldUiButtonComponents.NORMAL.instance("next", WorldUiButtonDirection.RIGHT);
    public static final WorldUiLargeButtonInstance DELIVER =
        WorldUiButtonComponents.LARGE_BUTTON.instance("deliver",
            WorldUiLargeButtonColor.GREEN,
            Component.literal("CONF."));
    private static final WorldUiButtonSet<SpecialOrderTerminalBlockEntity> BUTTONS = buttons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        java.util.ArrayList<WorldUiSurfaceDefinition> surfaces = new java.util.ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.display("main", DISPLAY_WIDTH, DISPLAY_HEIGHT));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<SpecialOrderTerminalBlockEntity> buttons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            SpecialOrderTerminalBlockEntity.class);
        PREVIOUS.install(builder, id("special_order/delivery_previous"),
            (context, terminal) -> result(terminal.changeSelection(-1)));
        NEXT.install(builder, id("special_order/delivery_next"),
            (context, terminal) -> result(terminal.changeSelection(1)));
        DELIVER.install(builder, id("special_order/deliver"),
            (context, terminal) -> result(terminal.deliverSelected(context.player())));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success() : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private SpecialOrderDeliveryTerminalWorldUi() {
    }
}
