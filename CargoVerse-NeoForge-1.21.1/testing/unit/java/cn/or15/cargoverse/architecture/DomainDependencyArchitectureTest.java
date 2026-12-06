package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stable dependency boundaries, not file lengths, private names or exact method bodies. */
class DomainDependencyArchitectureTest {
    @Test
    void domainModulesKeepTheirDependencyDirection() throws Exception {
        var violations = new ArrayList<String>();
        for (var file : CargoVerseTestKit.javaSources(path -> true)) {
            String path = file.toString().replace('\\', '/');
            String name = file.getFileName().toString();
            for (String line : CargoVerseTestKit.read(file).lines().map(String::trim)
                .filter(value -> value.startsWith("import ")).toList()) {
                boolean domainDtoDependency = path.contains("/network/dto/")
                    && line.contains("cn.or15.cargoverse.trade.");
                boolean clientDependency = (path.contains("/trade/") || path.contains("/cargo/") || path.contains("/navigation/"))
                    && !path.contains("/client/")
                    && (line.contains("cn.or15.cargoverse.client.") || line.contains("net.minecraft.client."));
                if (domainDtoDependency || clientDependency) {
                    violations.add(name + ": " + line);
                }
            }
        }
        assertTrue(violations.isEmpty(), String.join("\n", violations));
    }
}
