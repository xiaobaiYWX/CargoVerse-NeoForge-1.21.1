package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TradeMapInfoSelectionStateTest {
    @Test
    void selectionRemainsUntilExplicitlyClosed() {
        TradeMapInfoSelectionState state = new TradeMapInfoSelectionState();
        TradeMapTradePointMarker marker = marker();

        state.select(marker);
        assertEquals(marker.reference(), state.selected());
        state.select(marker);
        assertEquals(marker.reference(), state.selected());
        state.clear();
        assertNull(state.selected());
    }

    @Test
    void structureAndTradePointWithTheSameIdAreDifferentSelections() {
        var state = new TradeMapInfoSelectionState();
        var tradePoint = marker();
        var structure = new TradeMapStructureMarker(tradePoint.instanceId(),
            ResourceLocation.parse("minecraft:village_plains"),
            BlockPos.ZERO,
            0, 0, 1, 1, new TradeMapDiscoveryInfo("", 0L), 0L);

        state.select(structure);
        assertEquals(TradeMapSelectableMarker.Kind.STRUCTURE, state.selected().kind());
        assertEquals(structure.instanceId(), state.selected().instanceId());
        state.select(tradePoint);
        assertEquals(TradeMapSelectableMarker.Kind.TRADE_POINT, state.selected().kind());
        assertEquals(tradePoint.instanceId(), state.selected().instanceId());
        state.clear();
        assertNull(state.selected());
    }

    @Test
    void cargoHoverDistinguishesBothSectionsAndIgnoresGaps() {
        var marker = marker();
        assertEquals("cargoverse:ore", TradeMapMarkerInfoPanel.hoveredCargo(marker, 7, 55));
        assertEquals("cargoverse:food", TradeMapMarkerInfoPanel.hoveredCargo(marker, 7, 85));
        assertNull(TradeMapMarkerInfoPanel.hoveredCargo(marker, 23, 55));
        assertNull(TradeMapMarkerInfoPanel.hoveredCargo(marker, 25, 55));
        assertNull(TradeMapMarkerInfoPanel.hoveredCargo(marker, 7, 71));
    }

    private static TradeMapTradePointMarker marker() {
        return new TradeMapTradePointMarker("test",
            ResourceLocation.parse("cargoverse:test"), "Test", 1,
            BlockPos.ZERO, 0, 0, 1, 1,
            List.of("cargoverse:ore"), List.of("cargoverse:food"),
            new TradeMapDiscoveryInfo("", 0L), 1L);
    }
}
