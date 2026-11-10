package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.worldui.terminal.WarehouseInformationCabinetViewState;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WarehouseInformationCabinetDisplayTest {
    @Test
    void fixedCabinetSideProvidesOneInventoryColumnAtATime() {
        var input = entry("cargoverse:test/input", 0, 0, true, 8, -20);
        var output = entry("cargoverse:test/output", 3, 4, false, 12, 20);
        var inputState = new WarehouseInformationCabinetViewState(
            1, true, List.of(input), 2, true, 42);
        assertEquals("收购", inputState.selectedModeLabel());
        assertEquals(List.of(input), inputState.entries());
        assertEquals(2, inputState.selectedPage());
        var outputState = new WarehouseInformationCabinetViewState(
            2, true, List.of(output), 3, false, 42);
        assertEquals("销售商品", outputState.selectedModeLabel());
        assertEquals(List.of(output), outputState.entries());
        assertEquals(3, outputState.selectedPage());
        assertEquals(8, WarehouseInformationCabinetDisplay.NAME_SLOTS);
        assertEquals(12, WarehouseInformationCabinetDisplay.CAPACITY_SLOTS);
        assertEquals(8, WarehouseInformationCabinetDisplay.MODE_SLOTS);
    }

    @Test
    void inventoryPagesClampManualSelectionInGroupsOfFour() {
        assertEquals(1, WarehouseInformationCabinetDisplay.pageCount(0));
        assertEquals(1, WarehouseInformationCabinetDisplay.pageCount(4));
        assertEquals(2, WarehouseInformationCabinetDisplay.pageCount(5));
        assertEquals(0, WarehouseInformationCabinetDisplay.page(5, -1));
        assertEquals(0, WarehouseInformationCabinetDisplay.page(5, 0));
        assertEquals(1, WarehouseInformationCabinetDisplay.page(5, 1));
        assertEquals(1, WarehouseInformationCabinetDisplay.page(5, 9));
        assertEquals("1/2", WarehouseInformationCabinetDisplay.pageLabel(0, 5));
        assertEquals("2/2", WarehouseInformationCabinetDisplay.pageLabel(1, 5));
    }

    @Test
    void readoutsShowCapacityAndUnitPrice() {
        assertEquals("160/200", WarehouseInformationCabinetDisplay.capacityValue(
            entry("cargoverse:test/good", 160, 200, false, 8, 0), false));
        assertEquals("1.2K/2K", WarehouseInformationCabinetDisplay.capacityValue(
            entry("cargoverse:test/good", 1_234, 2_000, false, 8, 0), false));
        assertEquals("", WarehouseInformationCabinetDisplay.capacityValue(null, false));
        assertEquals("无限供应", WarehouseInformationCabinetDisplay.capacityValue(
            entry("cargoverse:test/good", 0, 0, true, 8, 0), false));
        assertEquals("长期收购", WarehouseInformationCabinetDisplay.capacityValue(
            entry("cargoverse:test/good", 0, 0, true, 8, 0), true));
        assertEquals("8VB/U", WarehouseInformationCabinetDisplay.priceValue(
            entry("cargoverse:test/good", 0, 0, true, 8, -20)));
    }

    private static WarehouseInformationEntry entry(String good, double supply,
                                                    double maximum,
                                                    boolean unlimited,
                                                    int price, int delta) {
        return new WarehouseInformationEntry(good, supply, maximum, unlimited,
            price, delta, "VB");
    }

}
