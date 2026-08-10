package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalBlockEntityPersistenceArchitectureTest {
    @Test
    void terminalBlockEntitiesDelegateNbtModels() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String spawner = Files.readString(root.resolve("CargoSpawnerBlockEntity.java"));
        String shop = Files.readString(root.resolve("ShopTerminalBlockEntity.java"));

        assertTrue(spawner.contains("CargoSpawnerPersistence.save("));
        assertTrue(spawner.contains("CargoSpawnerPersistence.load("));
        assertFalse(spawner.contains("tag.putString(\"TradePointId\""));
        assertTrue(shop.contains("ShopTerminalPersistence.save("));
        assertTrue(shop.contains("ShopTerminalPersistence.load("));
        assertFalse(shop.contains("new ListTag()"));
        assertTrue(Files.isRegularFile(root.resolve("CargoSpawnerPersistence.java")));
        assertTrue(Files.isRegularFile(root.resolve("ShopTerminalPersistence.java")));
    }
}
