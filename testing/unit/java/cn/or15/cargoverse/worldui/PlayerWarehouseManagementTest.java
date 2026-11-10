package cn.or15.cargoverse.worldui;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.worldui.terminal.*;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class PlayerWarehouseManagementTest {
    @Test void coreNoLongerOffersGoodsEditorAndWarehouseOwnsSetControl() {
        WorldUiBootstrap.bootstrap();
        var core = WorldUiDefinitionRegistry.GLOBAL.get(PlayerTradePointWorldUi.DEFINITION_ID).orElseThrow();
        assertTrue(core.surface("goods").isEmpty());
        var warehouse = WorldUiDefinitionRegistry.GLOBAL.get(PlayerWarehouseTerminalWorldUi.DEFINITION_ID).orElseThrow();
        assertTrue(warehouse.surface(PlayerWarehouseTerminalWorldUi.SETTINGS.buttonId()).isPresent());
        assertFalse(net.minecraft.world.MenuProvider.class.isAssignableFrom(PlayerTradePointBlockEntity.class));
    }
    @Test void managementSnapshotRoundTripsWithoutIntegrityOrPrices() {
        var snapshot = new PlayerWarehouseTransferSnapshot("Courier S", "minecraft:wheat", "Wheat",
            2, 3, 40, 1280, 5, 50, 10, false, true, true, "");
        assertEquals(snapshot, PlayerWarehouseTransferSnapshot.read(snapshot.write()));
        var fields = Arrays.stream(PlayerWarehouseTransferSnapshot.class.getRecordComponents())
            .map(RecordComponent::getName).collect(Collectors.toSet());
        assertTrue(fields.containsAll(List.of("containerUnits", "warehouseUnits", "requestedUnits")));
        assertTrue(fields.stream().noneMatch(name -> name.toLowerCase().contains("integrity")
            || name.toLowerCase().contains("price")));
        assertEquals(PlayerWarehouseTransferSnapshot.EMPTY, PlayerWarehouseTransferSnapshot.read(new net.minecraft.nbt.CompoundTag()));
    }
}
