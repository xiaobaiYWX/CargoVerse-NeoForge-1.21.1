package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RetiredTerminalRemovalTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot();
    private static final String IDS = "ship_velocity|production_line_terminal|cargo_machinery_terminal"
        + "|trade_point_terminal|sell_terminal|shipping_terminal";
    private static final Pattern RESOURCE_PATH = Pattern.compile("(^|/)(" + IDS + ")(/|\\.)");
    private static final Pattern REFERENCE = Pattern.compile("\\b(" + IDS + "|ship_sensor"
        + "|update_ship_sensor_radius)\\b|instrument\\.cargoverse\\.info\\.production_");
    private static final Pattern JAVA_TYPES = Pattern.compile("ShipVelocity|ShipSensor"
        + "|ProductionLineTerminal|CargoMachineryTerminalBlock|TradePointTerminalBlock"
        + "|SellTerminalBlock|ShippingTerminalBlock");

    @Test void noRetiredRegistrationsMenusPacketsOrUiIntegrationRemain() throws Exception {
        try (var paths = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(path);
                assertFalse(JAVA_TYPES.matcher(source).find(), () -> "Retired Java integration: " + path);
                assertFalse(REFERENCE.matcher(source).find(), () -> "Retired registration: " + path);
            }
        }
    }

    @Test void noDedicatedAssetsTranslationsDataOrStructureReferencesRemain() throws Exception {
        Path resources = ROOT.resolve("src/main/resources");
        try (var paths = Files.walk(resources)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String relative = resources.relativize(path).toString().replace('\\', '/');
                assertFalse(RESOURCE_PATH.matcher(relative).find(), () -> "Retired resource: " + relative);
                if (relative.endsWith(".json")) {
                    assertFalse(REFERENCE.matcher(Files.readString(path)).find(),
                        () -> "Retired JSON/translation reference: " + relative);
                } else if (relative.endsWith(".nbt")) {
                    try (var input = new GZIPInputStream(Files.newInputStream(path))) {
                        String nbt = new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
                        assertFalse(REFERENCE.matcher(nbt).find(), () -> "Retired template reference: " + relative);
                    }
                }
            }
        }
    }

    @Test void activeTradeAndVehicleHardwareRegistrationsArePreserved() throws Exception {
        String source = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/registry/ModBlocks.java"));
        for (String id : new String[] {"container_loader", "cargo_unloader", "cargo_manufacturing_platform",
                "trade_point_information_cabinet", "player_trade_point", "vehicle_instrument_base",
                "navigation_guide", "mass_trim_block"}) {
            assertTrue(source.contains("\"" + id + "\""), () -> "Active block unexpectedly removed: " + id);
        }
    }
}
