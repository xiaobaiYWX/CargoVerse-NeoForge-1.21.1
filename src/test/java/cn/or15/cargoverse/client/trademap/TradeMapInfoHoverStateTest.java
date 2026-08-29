package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapInfoHoverStateTest {
    private static final TradeMapViewport VIEW = TradeMapViewport.create(0, 0, 500, 400, 0, 0, 1);

    @Test
    void canCrossGapAndHoverGoodsWithoutThePanelFollowingMouse() {
        var state = new TradeMapInfoHoverState();
        var marker = marker();
        state.open(marker, VIEW, 108, 108, 105, 70, 100, 100);
        assertSame(marker, state.retain(VIEW, List.of(marker), 104, 104));
        assertSame(marker, state.retain(VIEW, List.of(marker), 170, 150));
        assertEquals(108, state.left());
        assertEquals(108, state.top());
        assertNull(state.retain(VIEW, List.of(marker), 250, 250));
        assertNull(state.retain(VIEW, List.of(marker), 170, 150));
    }

    @Test
    void changingViewportOrRemovingMarkerDropsOldHoverTargets() {
        var state = new TradeMapInfoHoverState();
        var marker = marker();
        state.open(marker, VIEW, 108, 108, 105, 70, 100, 100);
        assertNull(state.retain(TradeMapViewport.create(0, 0, 500, 400, 0, 0, 0.5), List.of(marker), 110, 110));
        state.open(marker, VIEW, 108, 108, 105, 70, 100, 100);
        assertNull(state.retain(VIEW, List.of(), 110, 110));
    }

    private static TradeMapTradePointMarker marker() {
        return new TradeMapTradePointMarker("test", ResourceLocation.parse("cargoverse:test"), "Test", 1,
            BlockPos.ZERO, 0, 0, 1, 1, List.of(), List.of("addon:agriculture/rice"), true,
            new TradeMapDiscoveryInfo("", 0), 0);
    }
}
