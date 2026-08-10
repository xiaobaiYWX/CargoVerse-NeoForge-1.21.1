package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ObsoleteDevelopmentCompatibilityArchitectureTest {
    @Test
    void retiredDevelopmentFormatsStayRemoved() throws Exception {
        Path main = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse");
        String tradeCodec = Files.readString(main.resolve("trade/TradePointStateCodec.java"));
        String shopTerminal = Files.readString(main.resolve("blockentity/ShopTerminalBlockEntity.java"));
        String cargoRepository = Files.readString(main.resolve("cargo/CargoInstanceRepository.java"));
        String cargoRuntime = Files.readString(main.resolve("cargo/CargoRuntimeSavedData.java"));

        assertFalse(Files.exists(main.resolve("trade/TradePointStateMigration.java")));
        assertFalse(tradeCodec.contains("CargoTypeStats"));
        assertFalse(shopTerminal.contains("VisibleCommodityIndices"));
        assertFalse(cargoRepository.contains("migrateLegacySnapshots"));
        assertFalse(cargoRuntime.contains("SnapshotSchemaVersion"));
    }
}
