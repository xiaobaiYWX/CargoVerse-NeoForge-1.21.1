package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientPacketDispatchArchitectureTest {
    @Test
    void clientBoundPacketsUseTheBoundDispatcherInsteadOfReflection() throws Exception {
        List<String> violations = new ArrayList<>();
        for (Path source : CargoVerseTestKit.javaSources(path -> {
            String normalized = path.toString().replace('\\', '/');
            return normalized.contains("/network/") && normalized.endsWith("Packet.java");
        })) {
            String content = CargoVerseTestKit.read(source);
            if (content.contains("Class.forName(") || content.contains("getMethod(")
                || content.contains("getDeclaredMethod(")) {
                violations.add(CargoVerseTestKit.projectRoot().relativize(source).toString());
            }
        }
        assertTrue(violations.isEmpty(), "Reflective client packet dispatch returned: " + violations);
    }
}
