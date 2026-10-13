package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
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

        assertControls(PlayerTradePointWorldUi.DEFINITION_ID,
            PlayerTradePointWorldUi.LARGE_BUTTONS.stream()
                .map(button -> button.buttonId()).collect(Collectors.toSet()));
        Set<String> warehouse = Stream.concat(
            PlayerWarehouseTerminalWorldUi.NORMAL_BUTTONS.stream()
                .map(button -> button.buttonId()),
            PlayerWarehouseTerminalWorldUi.LARGE_BUTTONS.stream()
                .map(button -> button.buttonId())).collect(
                    Collectors.toCollection(HashSet::new));
        PlayerWarehouseTerminalWorldUi.TOGGLE_BUTTONS.stream()
            .map(button -> button.buttonId()).forEach(warehouse::add);
        warehouse.add(PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.sliderId());
        assertControls(PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
            warehouse);
        assertControls(PlayerTradeBeaconWorldUi.DEFINITION_ID,
            Stream.concat(PlayerTradeBeaconWorldUi.TOGGLE_BUTTONS.stream()
                    .map(button -> button.buttonId()),
                PlayerTradeBeaconWorldUi.LARGE_BUTTONS.stream()
                    .map(button -> button.buttonId())).collect(Collectors.toSet()));

        Set<String> loader = ContainerLoaderWorldUi.PHYSICAL_BUTTONS.stream()
            .map(button -> button.buttonId()).collect(Collectors.toCollection(
                HashSet::new));
        loader.add(ContainerLoaderWorldUi.LOAD_BUTTON.buttonId());
        loader.add(ContainerLoaderWorldUi.AMOUNT_SLIDER.sliderId());
        assertControls(PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID, loader);

        Set<String> unloader = CargoUnloaderWorldUi.PHYSICAL_BUTTONS.stream()
            .map(button -> button.buttonId()).collect(Collectors.toCollection(
                HashSet::new));
        unloader.add(CargoUnloaderWorldUi.UNLOAD_BUTTON.buttonId());
        unloader.add(CargoUnloaderWorldUi.AMOUNT_SLIDER.sliderId());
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
