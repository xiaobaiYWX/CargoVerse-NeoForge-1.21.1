package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.SpecialOrderView;
import cn.or15.cargoverse.client.worldui.terminal.ProductionLineTerminalViewState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionLineTerminalMainDisplayTest {
    @Test
    void selectedOrderIsPresentedAsOneDenseMicrofichePage() {
        SpecialOrderView order = order("科研样本转运");
        var state = new ProductionLineTerminalViewState(1, true,
            List.of(order), 0, 0, 1);

        var content = ProductionLineTerminalMainDisplay.content(state);
        List<String> lines = content.textLines().stream()
            .map(line -> line.text().getString()).toList();

        assertEquals("科研样本转运", lines.getFirst());
        assertEquals(16, lines.size());
    }

    @Test
    void timeLimitUsesCompactMinutesAndSeconds() {
        assertEquals("29:00", ProductionLineTerminalMainDisplay.formatTime(34_800));
    }

    private static SpecialOrderView order(String name) {
        return new SpecialOrderView(UUID.randomUUID(), name, "深层地质样本",
            "SP 科研货柜", "research", "高级研究站", "station-2",
            2800.0D, 34_800, 12.0D, 100.0D, 1800, 62, 27,
            List.of(), List.of("cargoverse:minimum_integrity"));
    }
}
