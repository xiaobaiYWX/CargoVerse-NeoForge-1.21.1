package cn.or15.cargoverse.cargo.data;
import cn.or15.cargoverse.trade.TradePointTestData;
import org.junit.jupiter.api.Test;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import static org.junit.jupiter.api.Assertions.*;
class CargoDataSetTest {
    @Test void bundledEquipmentStillLoadsWithoutAnAbstractGoodRegistry() throws Exception {
        var containers=TradePointTestData.bundled("cargo_containers");
        var manufacturers=TradePointTestData.bundled("manufacturers");
        var data=CargoDataSet.fromJson(containers,manufacturers);
        assertEquals(containers.keySet(), data.containers().stream()
            .map(container -> container.id()).collect(java.util.stream.Collectors.toSet()));
        assertEquals(manufacturers.size(),data.manufacturers().size());
        for(var container:data.containers()) {
            assertTrue(data.resolveEmptyContainer(container.id()).isPresent());
            assertTrue(data.manufacturer(container.manufacturer()).isPresent());
        }
    }
    @Test void unknownManufacturerIsRejected() throws Exception {
        assertThrows(IllegalArgumentException.class,()->CargoDataSet.fromJson(
            TradePointTestData.bundled("cargo_containers"),Map.of()));
    }
    @Test void emptyEquipmentDefinitionsDoNotRequireAnyGoods() {
        var data=CargoDataSet.fromJson(Map.of(),Map.of());
        assertTrue(data.containers().isEmpty()); assertTrue(data.manufacturers().isEmpty());
    }
    @Test void absentItemPropertiesUseCodeOwnedDefaults() {
        var data=CargoDataSet.fromJson(Map.of(),Map.of());
        assertDoesNotThrow(()->data.setItemProperties(Map.of()));
        assertEquals(0.01,cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.fallback().unitMass());
    }
}
