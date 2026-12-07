package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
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

import java.util.ArrayList;
import java.util.List;

/** Instruments and the four physical controls of the registration terminal. */
public final class LicenseRegistrationTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "license_registration_terminal");
    public static final String SPLIT_FLAP = "split_flap";
    public static final String MICROFICHE = "microfiche";
    public static final WorldUiButtonInstance PREVIOUS =
        WorldUiButtonComponents.NORMAL.instance("previous_function",
            WorldUiButtonDirection.RIGHT);
    public static final WorldUiButtonInstance NEXT =
        WorldUiButtonComponents.NORMAL.instance("next_function",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiLargeButtonInstance RETURN =
        WorldUiButtonComponents.LARGE_BUTTON.instance("return",
            WorldUiLargeButtonColor.RED,
            Component.literal("RET"));
    public static final WorldUiLargeButtonInstance CONFIRM =
        WorldUiButtonComponents.LARGE_BUTTON.instance("confirm",
            WorldUiLargeButtonColor.GREEN,
            Component.literal("OK"));
    private static final WorldUiButtonSet<LicenseRegistrationTerminalBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>(List.of(
            WorldUiSurfaceDefinition.overlay(SPLIT_FLAP, 176, 24),
            WorldUiSurfaceDefinition.overlay(MICROFICHE, 176, 88)));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<LicenseRegistrationTerminalBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            LicenseRegistrationTerminalBlockEntity.class);
        PREVIOUS.install(builder, id("previous_function"),
            (context, terminal) -> result(terminal.changeTopLevelFunction(context.player(), -1)));
        NEXT.install(builder, id("next_function"),
            (context, terminal) -> result(terminal.changeTopLevelFunction(context.player(), 1)));
        RETURN.install(builder, id("return"),
            (context, terminal) -> result(terminal.returnToTopLevel()));
        CONFIRM.install(builder, id("confirm"),
            (context, terminal) -> result(terminal.enterSelectedFunction(
                context.player())));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String action) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "license_registration_terminal/" + action);
    }

    private LicenseRegistrationTerminalWorldUi() {}
}
