package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDataAccessArchitectureTest {
    @Test
    void cargoBusinessCodeCannotBypassTheRepository() throws Exception {
        List<String> violations = new ArrayList<>();
        for (Path source : CargoVerseTestKit.javaSources(path -> true)) {
            String normalized = source.toString().replace('\\', '/');
            if (normalized.endsWith("/cargo/CargoInstanceRepository.java")
                || normalized.endsWith("/cargo/CargoRuntimeSavedData.java")
                || normalized.endsWith("/cargo/CargoRuntimeLocationIndex.java")
                || normalized.endsWith("/cargo/CargoBoxSavedData.java")) {
                continue;
            }
            String content = CargoVerseTestKit.read(source);
            if (content.contains("CargoRuntimeSavedData.get(") || content.contains("CargoBoxSavedData.get(")) {
                violations.add(CargoVerseTestKit.projectRoot().relativize(source).toString());
            }
        }
        assertTrue(violations.isEmpty(), "Direct cargo SavedData access outside repository: " + violations);
    }

    @Test
    void legacyJavaPackageDoesNotReturn() throws Exception {
        List<String> violations = new ArrayList<>();
        for (Path source : CargoVerseTestKit.javaSources(path -> true)) {
            if (CargoVerseTestKit.read(source).contains("cn.or15.vstrade")) {
                violations.add(CargoVerseTestKit.projectRoot().relativize(source).toString());
            }
        }
        assertTrue(violations.isEmpty(), "Legacy package references: " + violations);
    }

    @Test
    void shippingTerminalUsesTheOwnerIndex() throws Exception {
        String terminal = CargoVerseTestKit.read(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/ShippingTerminalBlockEntity.java"));
        assertTrue(terminal.contains("repository.ownedBy(player.getUUID())"));
        assertFalse(terminal.contains("repository.all()"), "Shipping terminal must not scan the full cargo repository");
    }
}
