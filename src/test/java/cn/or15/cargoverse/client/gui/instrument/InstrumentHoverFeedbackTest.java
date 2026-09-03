package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstrumentHoverFeedbackTest {
    @AfterEach
    void clearPendingHudCandidate() {
        InstrumentHoverHud.consume();
    }

    @Test
    void nearestInstrumentOwnsTheCrosshairTooltip() {
        InstrumentInfo farther = new InstrumentInfo(
            Component.literal("far"), Component.empty());
        InstrumentInfo nearer = new InstrumentInfo(
            Component.literal("near"), Component.empty());

        InstrumentHoverHud.offer(farther, 9.0D);
        InstrumentHoverHud.offer(nearer, 4.0D);

        assertEquals(nearer, InstrumentHoverHud.consume().info());
        assertNull(InstrumentHoverHud.consume());
    }

    @Test
    void outlineThicknessStaysInsideSmallAndLargeInstruments() {
        assertEquals(0.25D, InstrumentHoverFeedback.outlineThickness(
            new SurfaceRect(0, 0, 10, 2)));
        assertEquals(1.5D, InstrumentHoverFeedback.outlineThickness(
            new SurfaceRect(0, 0, 100, 100)));
        assertEquals(0.1D, InstrumentHoverFeedback.outlineThickness(
            new SurfaceRect(0, 0, 10, 0.2D)));
    }

    @Test
    void localizedPurposeRejectsInvalidTranslationPaths() {
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentInfo.localized("bad purpose"));
    }
}
