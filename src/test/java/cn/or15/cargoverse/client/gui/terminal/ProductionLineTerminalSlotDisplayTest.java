package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.CargoAmountView;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.ProductionLineView;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ProductionLineTerminalSlotDisplayTest {
    @Test
    void slotOrderDirectlyDefinesTopToBottomPriorityWithoutNumbers() {
        ProductionLineView high = line("high", "高优先级生产线");
        ProductionLineView low = line("low", "低优先级生产线");

        List<String> names = ProductionLineTerminalSlotDisplay.slotNames(
            List.of(low, high), List.of("high", "", "low", "missing", ""));

        assertEquals(List.of("高优先级生产线", "", "低优先级生产线", "", ""), names);
        names.forEach(name -> assertFalse(name.matches("^\\d+.*")));
    }

    @Test
    void longNamesFitSevenFlapsAndKeepAnEllipsis() {
        String fitted = ProductionLineTerminalSlotDisplay.fitName(
            "超长精密机械组件制造生产线");

        assertEquals("超长精密机械…", fitted);
        assertEquals(ProductionLineTerminalSlotDisplay.NAME_SLOTS,
            fitted.codePointCount(0, fitted.length()));
    }

    @Test
    void shortAndEmptyNamesRemainUnchanged() {
        assertEquals("基础农业", ProductionLineTerminalSlotDisplay.fitName("基础农业"));
        assertEquals("", ProductionLineTerminalSlotDisplay.fitName(null));
    }

    @Test
    void slotLightsDistinguishSelectedOccupiedAndEmptySlots() {
        assertEquals(StatusLight.State.GREEN,
            ProductionLineTerminalSlotDisplay.indicatorState("", true));
        assertEquals(StatusLight.State.YELLOW,
            ProductionLineTerminalSlotDisplay.indicatorState("基础农业", false));
        assertEquals(StatusLight.State.OFF,
            ProductionLineTerminalSlotDisplay.indicatorState("", false));
        assertEquals(StatusLight.State.OFF,
            ProductionLineTerminalSlotDisplay.indicatorState(null, false));
    }

    private static ProductionLineView line(String key, String name) {
        return new ProductionLineView(key, name, List.of(),
            new CargoAmountView("cargoverse:agriculture/wheat", 1.0D));
    }
}
