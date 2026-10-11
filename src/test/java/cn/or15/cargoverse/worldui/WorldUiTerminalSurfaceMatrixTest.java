package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Automated preflight for every gameplay terminal surface matrix. */
class WorldUiTerminalSurfaceMatrixTest {
    private static final BlockPos CONTROLLER = new BlockPos(37, 81, -19);

    @Test
    void everySupportedFacingMatchesItsDefinitionAndRoundTripsSurfaceCenters() {
        WorldUiBootstrap.bootstrap();
        for (Terminal terminal : terminals()) {
            WorldUiDefinition definition = WorldUiDefinitionRegistry.GLOBAL
                .get(terminal.definitionId()).orElseThrow();
            Set<String> expectedIds = new HashSet<>();
            for (WorldUiSurfaceDefinition surface : definition.surfaces()) {
                assertTrue(expectedIds.add(surface.id()), terminal.name());
            }
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                List<SurfaceAnchor> anchors = terminal.anchors(facing);
                assertEquals(expectedIds, anchors.stream().map(
                    SurfaceAnchor::surfaceId).collect(java.util.stream.Collectors.toSet()),
                    terminal.name() + "/" + facing);
                assertEquals(expectedIds.size(), anchors.size(),
                    terminal.name() + "/" + facing);
                for (SurfaceAnchor anchor : anchors) {
                    WorldUiSurfaceDefinition surface = definition.surface(
                        anchor.surfaceId()).orElseThrow();
                    assertEquals(surface.canvasWidth(), anchor.canvasWidth());
                    assertEquals(surface.canvasHeight(), anchor.canvasHeight());
                    assertEquals(facing, anchor.interactionFace());

                    Vec3 center = anchor.point(anchor.canvasWidth() * 0.5D,
                        anchor.canvasHeight() * 0.5D, 0.0D);
                    SurfaceHit projected = SurfaceTransform.hit(anchor, center,
                        facing, 1.0E-7D).orElseThrow();
                    assertEquals(anchor.canvasWidth() * 0.5D,
                        projected.canvasX(), 1.0E-7D);
                    assertEquals(anchor.canvasHeight() * 0.5D,
                        projected.canvasY(), 1.0E-7D);

                    SurfaceHit rayHit = SurfaceTransform.rayHit(anchor,
                        center.add(anchor.normal().scale(2.0D)),
                        anchor.normal().scale(-1.0D), 3.0D).orElseThrow();
                    assertEquals(0.5D, rayHit.normalizedX(), 1.0E-7D);
                    assertEquals(0.5D, rayHit.normalizedY(), 1.0E-7D);
                    if (surface.kind() == WorldUiSurfaceKind.CONTROL) {
                        assertTrue(surface.hit(projected.canvasX(),
                            projected.canvasY()).isPresent(),
                            terminal.name() + "/" + facing + "/" + anchor.surfaceId());
                    }
                }
            }
        }
    }

    private static List<Terminal> terminals() {
        return List.of(
            new Terminal("production_line_terminal",
                ProductionLineTerminalWorldUi.DEFINITION_ID,
                facing -> ProductionLineTerminalSurfaces.create(CONTROLLER, facing)),
            new Terminal("trade_point_information_cabinet",
                TradePointInformationCabinetWorldUi.DEFINITION_ID,
                facing -> TradePointInformationCabinetSurfaces.create(CONTROLLER, facing)),
            new Terminal("warehouse_information_cabinet",
                WarehouseInformationCabinetWorldUi.DEFINITION_ID,
                facing -> WarehouseInformationCabinetSurfaces.create(CONTROLLER, facing)),
            new Terminal("container_loader", ContainerLoaderWorldUi.DEFINITION_ID,
                facing -> ContainerLoaderSurfaces.create(CONTROLLER, facing, 61.0D)),
            new Terminal("cargo_unloader", CargoUnloaderWorldUi.DEFINITION_ID,
                facing -> CargoUnloaderSurfaces.create(CONTROLLER, facing, 61.0D)),
            new Terminal("player_container_loader",
                PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
                facing -> ContainerLoaderSurfaces.create(CONTROLLER, facing,
                    61.0D)),
            new Terminal("player_cargo_unloader",
                PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
                facing -> CargoUnloaderSurfaces.create(CONTROLLER, facing,
                    61.0D)),
            new Terminal("player_trade_point",
                PlayerTradePointWorldUi.DEFINITION_ID,
                facing -> PlayerTradePointSurfaces.create(CONTROLLER, facing)),
            new Terminal("player_warehouse_terminal",
                PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
                facing -> PlayerWarehouseTerminalSurfaces.create(CONTROLLER,
                    facing)),
            new Terminal("player_trade_beacon",
                PlayerTradeBeaconWorldUi.DEFINITION_ID,
                facing -> PlayerTradeBeaconSurfaces.create(CONTROLLER, facing)),
            new Terminal("cargo_manufacturing_platform",
                CargoManufacturingPlatformWorldUi.DEFINITION_ID,
                facing -> CargoManufacturingPlatformSurfaces.create(CONTROLLER, facing)),
            new Terminal("license_registration_terminal",
                LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                facing -> LicenseRegistrationTerminalSurfaces.create(
                    CONTROLLER, facing))
        );
    }

    private record Terminal(String name, ResourceLocation definitionId,
                            java.util.function.Function<Direction,
                                List<SurfaceAnchor>> factory) {
        List<SurfaceAnchor> anchors(Direction facing) { return factory.apply(facing); }
    }
}
