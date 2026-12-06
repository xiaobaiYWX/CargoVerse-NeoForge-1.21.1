package cn.or15.cargoverse.architecture;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ItemTradeBoundaryCleanupTest {
    @Test void itemSelectionContainsTransportIdentityButNoGlobalEconomicProduct() {
        assertEquals(Set.of("identity", "displayName", "transport"), Arrays.stream(ItemCargoOption.class.getRecordComponents())
            .map(java.lang.reflect.RecordComponent::getName).collect(Collectors.toSet()));
        var source = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/trade/item");
        for (String name : Set.of("Product", "Catalog", "GameTests"))
            assertFalse(Files.exists(source.resolve("ItemMarket" + name + ".java")));
    }
}
