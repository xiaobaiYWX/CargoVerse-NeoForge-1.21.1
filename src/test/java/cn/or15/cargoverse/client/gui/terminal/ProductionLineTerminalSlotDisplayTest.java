package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.SpecialOrderView;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductionLineTerminalSlotDisplayTest {
    @Test
    void dailyOrdersFillFiveRowsInOfferOrder() {
        List<String> names = ProductionLineTerminalSlotDisplay.slotNames(
            List.of(order("科研样本转运"), order("紧急零件配送")));
        assertEquals(List.of("科研样本转运", "紧急零件配送", "", "", ""), names);
    }

    @Test
    void longNamesFitSevenFlapsAndKeepAnEllipsis() {
        String fitted = ProductionLineTerminalSlotDisplay.fitName(
            "超长精密机械组件特殊运输订单");
        assertEquals("超长精密机械…", fitted);
        assertEquals(ProductionLineTerminalSlotDisplay.NAME_SLOTS,
            fitted.codePointCount(0, fitted.length()));
    }

    @Test
    void slotLightsDistinguishSelectedOccupiedAndEmptySlots() {
        assertEquals(StatusLight.State.GREEN,
            ProductionLineTerminalSlotDisplay.indicatorState("科研样本", true));
        assertEquals(StatusLight.State.YELLOW,
            ProductionLineTerminalSlotDisplay.indicatorState("科研样本", false));
        assertEquals(StatusLight.State.OFF,
            ProductionLineTerminalSlotDisplay.indicatorState("", false));
    }

    private static SpecialOrderView order(String name) {
        return new SpecialOrderView(UUID.randomUUID(), name, "样本", "SP 货柜",
            "research", "研究站", "station", 1000, 12000, 10, 100,
            100, 10, 5, List.of(), List.of());
    }
}
