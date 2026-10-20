package cn.or15.cargoverse.architecture;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetSurfaces;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class ItemTradeBoundaryCleanupTest {
    @Test void itemSelectionContainsTransportIdentityButNoGlobalEconomicProduct() {
        assertEquals(Set.of("identity", "displayName", "transport"), Arrays.stream(ItemCargoOption.class.getRecordComponents())
            .map(java.lang.reflect.RecordComponent::getName).collect(Collectors.toSet()));
        var source = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/trade/item");
        for (String name : Set.of("Product", "Catalog", "GameTests"))
            assertFalse(Files.exists(source.resolve("ItemMarket" + name + ".java")));
    }

    @Test void playerInformationCabinetKeepsFunctionalRowsWithoutFictitiousMarketTrend() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var surfaces = PlayerWarehouseInformationCabinetSurfaces.create(BlockPos.ZERO, facing);
            assertEquals(22, surfaces.size());
            var ids = surfaces.stream().map(value -> value.surfaceId()).collect(Collectors.toSet());
            assertEquals(surfaces.size(), ids.size());
            for (int row = 0; row < 4; row++) {
                String prefix = "entry_" + row + "_";
                for (String field : Set.of("name", "capacity", "price", "icon")) assertTrue(ids.contains(prefix + field));
                assertFalse(ids.contains(prefix + "trend"));
            }
        }
    }
}
