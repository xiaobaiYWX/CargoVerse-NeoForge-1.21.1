package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiToggleInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Broadcast instruments and owner-only controls for a player beacon. */
public final class PlayerTradeBeaconWorldUi {
    public static final ResourceLocation DEFINITION_ID = id(
        "player_trade_beacon");
    public static final String NAME = "broadcast_name";
    public static final String STATUS = "broadcast_status";
    public static final WorldUiToggleInstance BROADCAST_TOGGLE =
        WorldUiButtonComponents.TOGGLE_SWITCH.instance("broadcast_toggle");
    public static final WorldUiLargeButtonInstance SETTINGS =
        WorldUiButtonComponents.LARGE_BUTTON.instance("settings",
            WorldUiLargeButtonColor.YELLOW, Component.literal("SET"));
    public static final List<WorldUiToggleInstance> TOGGLE_BUTTONS = List.of(
        BROADCAST_TOGGLE);
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS = List.of(
        SETTINGS);
    private static final WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay(NAME, 352, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(STATUS, 160, 32));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointAuxiliaryBlockEntity.class);
        BROADCAST_TOGGLE.install(builder, id("player_beacon/toggle"),
            (context, beacon) -> result(beacon.toggleBeaconBroadcast(
                context.player())));
        SETTINGS.install(builder, id("player_beacon/settings"),
            (context, beacon) -> result(beacon.openBeaconSettings(
                context.player())));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            path);
    }

    private PlayerTradeBeaconWorldUi() {}
}
