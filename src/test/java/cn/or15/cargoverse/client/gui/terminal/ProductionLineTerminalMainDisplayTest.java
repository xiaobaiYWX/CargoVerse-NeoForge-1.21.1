package cn.or15.cargoverse.client.gui.terminal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionLineTerminalMainDisplayTest {
    @Test
    void titleKeepsPageNumberWhenTheDisplayNameMustBeShortened() {
        String title = ProductionLineTerminalMainDisplay.titleValue(
            "这是一条名称非常非常长的高科技精密机械零件生产线", 11, 24);

        assertTrue(title.endsWith(" 12/24"));
        assertTrue(title.contains("…"));
        assertTrue(title.codePointCount(0, title.length())
            <= ProductionLineTerminalMainDisplay.TITLE_SLOTS);
    }

    @Test
    void suffixFittingCountsUnicodeCodePointsInsteadOfUtf16Units() {
        String value = ProductionLineTerminalMainDisplay.fitWithSuffix(
            "矿物😀运输组件", " ×12", 10);

        assertEquals("矿物😀运输… ×12", value);
        assertEquals(10, value.codePointCount(0, value.length()));
    }

    @Test
    void inputsAdvanceThreeAtATimeEveryThreeSeconds() {
        var cycle = new ProductionLineTerminalMainDisplay.InputPageCycle();

        assertEquals(0, cycle.page("line_a", 7, 100));
        assertEquals(0, cycle.page("line_a", 7, 102));
        assertEquals(1, cycle.page("line_a", 7, 103));
        assertEquals(2, cycle.page("line_a", 7, 106));
        assertEquals(0, cycle.page("line_a", 7, 109));
    }

    @Test
    void selectingAnotherLineRestartsItsInputCycle() {
        var cycle = new ProductionLineTerminalMainDisplay.InputPageCycle();

        assertEquals(0, cycle.page("line_a", 6, 10));
        assertEquals(1, cycle.page("line_a", 6, 13));
        assertEquals(0, cycle.page("line_b", 6, 14));
        assertEquals(1, cycle.page("line_b", 6, 17));
    }
}
