package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Guards the instrument and physical-control contract of player terminals. */
class PlayerTradeTerminalWorldUiConsistencyTest {
    @Test
    void everyDeclaredPlayerTerminalControlHasOneRegisteredSurface() {
        WorldUiBootstrap.bootstrap();

        Set<String> warehouseControls = Stream.concat(
            cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi.NORMAL_BUTTONS.stream().map(button -> button.buttonId()),
            cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi.LARGE_BUTTONS.stream().map(button -> button.buttonId()))
            .collect(Collectors.toCollection(HashSet::new));
        warehouseControls.add(cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi.MODE_TOGGLE.buttonId());
        warehouseControls.add(cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.sliderId());
        assertControls(cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi.DEFINITION_ID, warehouseControls);

        assertControls(PlayerTradePointWorldUi.DEFINITION_ID,
            Stream.concat(PlayerTradePointWorldUi.LARGE_BUTTONS.stream()
                .map(button -> button.buttonId()), Stream.of(PlayerTradePointWorldUi.EJECT.buttonId())).collect(Collectors.toSet()));
        assertControls(PlayerTradeBeaconWorldUi.DEFINITION_ID,
            Stream.concat(PlayerTradeBeaconWorldUi.TOGGLE_BUTTONS.stream()
                    .map(button -> button.buttonId()),
                PlayerTradeBeaconWorldUi.LARGE_BUTTONS.stream()
                    .map(button -> button.buttonId())).collect(Collectors.toSet()));

        Set<String> loader = PlayerCargoTerminalWorldUi.LOADER_PHYSICAL_BUTTONS.stream()
            .map(button -> button.buttonId()).collect(Collectors.toCollection(
                HashSet::new));
        loader.add(PlayerCargoTerminalWorldUi.SELECT_BUTTON.buttonId());
        loader.add(PlayerCargoTerminalWorldUi.AREA_VISIBILITY_TOGGLE.buttonId());
        loader.add(PlayerCargoTerminalWorldUi.AMOUNT_SLIDER.sliderId());
        assertControls(PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID, loader);

        Set<String> unloader = PlayerCargoTerminalWorldUi.UNLOADER_PHYSICAL_BUTTONS.stream()
            .map(button -> button.buttonId()).collect(Collectors.toCollection(
                HashSet::new));
        unloader.add(PlayerCargoTerminalWorldUi.ACQUISITION_PREVIEW_BUTTON.buttonId());
        unloader.add(PlayerCargoTerminalWorldUi.AREA_VISIBILITY_TOGGLE.buttonId());
        unloader.add(PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.sliderId());
        assertControls(PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
            unloader);
    }

    private static void assertControls(ResourceLocation definitionId,
                                       Set<String> expected) {
        WorldUiDefinition definition = WorldUiDefinitionRegistry.GLOBAL
            .get(definitionId).orElseThrow();
        Set<String> actual = definition.surfaces().stream()
            .filter(surface -> surface.kind() == WorldUiSurfaceKind.CONTROL)
            .map(WorldUiSurfaceDefinition::id).collect(Collectors.toSet());
        assertEquals(expected, actual, definitionId.toString());
    }
}
