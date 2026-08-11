package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointServiceArchitectureTest {
    @Test
    void legacyFacadeIsRemovedAndDependenciesUseNarrowServices() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse");
        assertTrue(Files.notExists(root.resolve("trade/TradePointEconomyHelper.java")));
        assertTrue(Files.isRegularFile(root.resolve("trade/TradePointDefinitionResolver.java")));
        assertTrue(Files.isRegularFile(root.resolve("trade/TradePointRegistrationService.java")));
        assertTrue(Files.isRegularFile(root.resolve("network/dto/TradePointSnapshot.java")));
        assertTrue(Files.isRegularFile(root.resolve("network/dto/TradePointSupplyEntry.java")));
        assertTrue(Files.isRegularFile(root.resolve("trade/TradePointSnapshotFactory.java")));
        assertFalse(Files.readString(root.resolve("network/dto/TradePointSnapshot.java"))
            .contains("cn.or15.cargoverse.trade"), "Network DTO must not depend on trade domain services");

        List<String> violations = new ArrayList<>();
        for (Path source : CargoVerseTestKit.javaSources(path -> true)) {
            String content = CargoVerseTestKit.read(source);
            if (content.contains("TradePointEconomyHelper")) {
                violations.add(CargoVerseTestKit.projectRoot().relativize(source).toString());
            }
        }
        assertTrue(violations.isEmpty(), "Legacy trade facade is still referenced: " + violations);
    }
}
