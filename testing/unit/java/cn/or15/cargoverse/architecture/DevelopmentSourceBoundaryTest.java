package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GameTest discovery hooks and fixture helpers must not become production dependencies. */
class DevelopmentSourceBoundaryTest {
    @Test
    void productionSourcesDoNotDependOnGameTestInfrastructure() throws Exception {
        var violations = new ArrayList<String>();
        for (var source : CargoVerseTestKit.javaSources(path -> true)) {
            for (String line : CargoVerseTestKit.read(source).lines().map(String::strip).toList()) {
                if (line.startsWith("import ") && (line.contains("net.minecraft.gametest.")
                    || line.contains("net.neoforged.neoforge.gametest.")
                    || line.contains("dev.ryanhcode.sable.neoforge.gametest."))) {
                    violations.add(source.getFileName() + ": " + line);
                }
            }
        }
        assertTrue(violations.isEmpty(), String.join("\n", violations));
    }
}
