package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapInfoSelectionStateTest {
    @Test
    void clickTogglesPersistentTradePointSelection() {
        TradeMapInfoSelectionState state = new TradeMapInfoSelectionState();
        TradeMapTradePointMarker marker = marker();

        state.toggle(marker);
        assertTrue(state.isSelected());
        assertSame(marker, state.selected(List.of(marker)));
        assertNull(state.selected(List.of()));
        assertFalse(state.isSelected());

        state.toggle(marker);
        state.toggle(marker);
        assertFalse(state.isSelected());
        assertNull(state.selected(List.of(marker)));
    }

    private static TradeMapTradePointMarker marker() {
        return new TradeMapTradePointMarker("test",
            ResourceLocation.parse("cargoverse:test"), "Test", 1,
            BlockPos.ZERO, 0, 0, 1, 1,
            List.of("cargoverse:ore"), List.of("cargoverse:food"),
            new TradeMapDiscoveryInfo("", 0L), 1L);
    }
}
