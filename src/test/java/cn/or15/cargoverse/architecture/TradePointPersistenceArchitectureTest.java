package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointPersistenceArchitectureTest {
    @Test
    void savedDataDelegatesCurrentPersistenceModelsAndStores() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/trade");
        String savedData = Files.readString(root.resolve("TradePointEconomySavedData.java"));
        assertTrue(savedData.lines().count() <= 150, "TradePoint SavedData became a data-layer monolith again");
        assertFalse(savedData.contains("ListTag") || savedData.contains("public record "));
        assertFalse(savedData.contains("Map<String,"), "SavedData directly owns persistence maps");
        assertTrue(savedData.contains("TradePointStateCodec.decode("));
        assertTrue(savedData.contains("TradePointStateCodec.encode("));

        for (String module : List.of("TradePointStateCodec.java",
            "TradePointRegistrationStore.java",
            "TradePointStateStore.java", "TradePointStateCleanup.java", "TradePointState.java",
            "CargoGoodEconomyState.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing trade persistence module: " + module);
        }
        for (String removed : List.of("TradePointDynamicStateStore.java", "TradePointDynamicState.java",
            "TradePointDynamicStateService.java", "TradePointSaleSlot.java", "CargoSaleDefinition.java")) {
            assertFalse(Files.exists(root.resolve(removed)), "Removed cargo-sale assembly returned: " + removed);
        }

        String allSources = Files.readString(root.resolve("TradePointState.java"));
        assertFalse(allSources.contains("CompoundTag") || allSources.contains("ListTag"),
            "Domain state records contain NBT encoding concerns");
    }
}
