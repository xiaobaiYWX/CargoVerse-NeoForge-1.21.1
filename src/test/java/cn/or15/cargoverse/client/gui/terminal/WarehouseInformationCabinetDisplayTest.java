package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import cn.or15.cargoverse.client.worldui.terminal.WarehouseInformationCabinetViewState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WarehouseInformationCabinetDisplayTest {
    @Test
    void fixedCabinetSideProvidesOneInventoryColumnAtATime() {
        var input = "cargoverse:test/input";
        var output = new TradePointSupplyEntry("cargoverse:test/output", 3, 4);
        var inputState = new WarehouseInformationCabinetViewState(
            1, true, List.of(input), List.of(), 2, true, 42);
        assertEquals("收购", inputState.selectedModeLabel());
        assertEquals(List.of(input), inputState.acquisitionGoods());
        assertEquals(2, inputState.selectedPage());
        var outputState = new WarehouseInformationCabinetViewState(
            2, true, List.of(), List.of(output), 3, false, 42);
        assertEquals("出售", outputState.selectedModeLabel());
        assertEquals(List.of(output), outputState.outputEntries());
        assertEquals(3, outputState.selectedPage());
        assertEquals(24, WarehouseInformationCabinetDisplay.ENTRY_SLOTS);
        assertEquals(9, WarehouseInformationCabinetDisplay.CAPACITY_SLOTS);
        assertEquals(7, WarehouseInformationCabinetDisplay.MODE_SLOTS);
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
    void stockRatioIsClampedAndRejectsInvalidCapacity() {
        assertEquals(0.0D, WarehouseInformationCabinetDisplay.normalized(null));
        assertEquals(0.0D, WarehouseInformationCabinetDisplay.normalized(
            new TradePointSupplyEntry("cargoverse:test/good", 5.0D, 0.0D)));
        assertEquals(0.25D, WarehouseInformationCabinetDisplay.normalized(
            new TradePointSupplyEntry("cargoverse:test/good", 25.0D, 100.0D)));
        assertEquals(1.0D, WarehouseInformationCabinetDisplay.normalized(
            new TradePointSupplyEntry("cargoverse:test/good", 120.0D, 100.0D)));
    }

    @Test
    void capacityReadoutShowsCurrentAndMaximumWithoutPollutingTheName() {
        assertEquals("160/200", WarehouseInformationCabinetDisplay.capacityValue(
            new TradePointSupplyEntry("cargoverse:test/good", 160.0D, 200.0D)));
        assertEquals("1.2K/2K", WarehouseInformationCabinetDisplay.capacityValue(
            new TradePointSupplyEntry("cargoverse:test/good", 1_234.0D, 2_000.0D)));
        assertEquals("", WarehouseInformationCabinetDisplay.capacityValue(null));
        assertEquals("无限供应", WarehouseInformationCabinetDisplay.capacityValue(
            new TradePointSupplyEntry("cargoverse:test/good", 0, 0, true)));
    }

}
