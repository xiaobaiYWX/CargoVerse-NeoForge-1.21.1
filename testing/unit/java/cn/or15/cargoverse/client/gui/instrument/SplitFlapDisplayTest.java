package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class SplitFlapDisplayTest {
    @Test
    void cachesCharactersAndFinishedFramesWithoutChangingAlignmentOrUnicode() {
        var display = new SplitFlapDisplay(4);
        var state = display.createAnimationState();
        var initial = state.frames(display, "A🚢", 0L);
        assertSame(initial, state.frames(display, new String("A🚢"), 1L));
        state.frames(display, "B🚢", 2L);
        var settled = state.frames(display, "B🚢", 3_000_000_000L);
        assertNotSame(initial, settled);
        assertEquals(List.of(" ", " ", "B", "🚢"), settled.stream().map(SplitFlapDisplay.SlotFrame::character).toList());
        assertSame(settled, state.frames(display, "B🚢", 4_000_000_000L));
        assertSame(display.stableFrames("B🚢"), display.stableFrames(new String("B🚢")));
        var leftAligned = new SplitFlapDisplay(4, SplitFlapDisplay.Alignment.LEFT);
        var changedLayout = state.frames(leftAligned, "B🚢", 5_000_000_000L);
        assertNotSame(settled, changedLayout);
        assertEquals("B", state.frames(leftAligned, "B🚢", 8_000_000_000L).getFirst().character());
    }

    @Test
    void settledSlotsAreReusedWhileOtherSlotsAnimate() {
        var state = new SplitFlapDisplay(2).createAnimationState();
        var before = state.frames(List.of("1", "A"), 0L);
        var during = state.frames(List.of("2", "A"), 1L);
        var later = state.frames(List.of("2", "A"), 2L);
        assertSame(during.get(1), later.get(1));
        var finished = state.frames(List.of("2", "A"), 1_000_000_000L);
        assertSame(finished, state.frames(List.of("2", "A"), 2_000_000_000L));
        assertEquals(before.get(1), finished.get(1));
    }

    @Test
    void rightAlignmentPadsAndKeepsTheLeastSignificantCharacters() {
        SplitFlapDisplay display = new SplitFlapDisplay(6);
        assertEquals(List.of(" ", " ", "1", "2", "8", "4"),
            display.displayedCharacters("1284"));
        assertEquals(List.of("3", "4", "5", "6", "7", "8"),
            display.displayedCharacters("12345678"));
    }

    @Test
    void leftAndCenterAlignmentHaveStableSlots() {
        assertEquals(List.of("A", "B", " ", " ", " "),
            new SplitFlapDisplay(5, SplitFlapDisplay.Alignment.LEFT)
                .displayedCharacters("AB"));
        assertEquals(List.of(" ", "A", "B", " ", " "),
            new SplitFlapDisplay(5, SplitFlapDisplay.Alignment.CENTER)
                .displayedCharacters("AB"));
    }

    @Test
    void supplementaryUnicodeCharactersOccupyOneSlot() {
        assertEquals(List.of(" ", "A", "🚚"),
            new SplitFlapDisplay(3).displayedCharacters("A🚚"));
    }

    @Test
    void slotCountIsBounded() {
        assertThrows(IllegalArgumentException.class, () -> new SplitFlapDisplay(0));
        assertThrows(IllegalArgumentException.class,
            () -> new SplitFlapDisplay(SplitFlapDisplay.MAX_SLOTS + 1));
    }

    @Test
    void nextDigitUsesSixHundredthsSecondWholeCharacterFlip() {
        SplitFlapDisplay display = new SplitFlapDisplay(1);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        long start = 1_000_000_000L;

        SplitFlapDisplay.SlotFrame initial = state.frames(List.of("9"), start).getFirst();
        assertEquals("9", initial.character());
        assertFalse(initial.animated());

        SplitFlapDisplay.SlotFrame started = state.frames(List.of("0"), start).getFirst();
        assertEquals("9", started.character());
        assertTrue(started.animated());
        assertEquals(1.0D, started.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame folded = state.frames(List.of("0"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS / 2L).getFirst();
        assertEquals("0", folded.character());
        assertTrue(folded.animated());
        assertEquals(0.0D, folded.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame opening = state.frames(List.of("0"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS * 3L / 4L).getFirst();
        assertEquals("0", opening.character());
        assertEquals(0.5D, opening.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame settled = state.frames(List.of("0"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS).getFirst();
        assertEquals("0", settled.character());
        assertFalse(settled.animated());
        assertEquals(1.0D, settled.verticalFactor(), 0.0001D);
    }

    @Test
    void previousDigitAlsoUsesOneWholeCharacterFlip() {
        SplitFlapDisplay display = new SplitFlapDisplay(1);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        long start = 1_500_000_000L;
        state.frames(List.of("4"), start);
        state.frames(List.of("3"), start);

        SplitFlapDisplay.SlotFrame folded = state.frames(List.of("3"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS / 2L).getFirst();
        assertEquals("3", folded.character());
        assertTrue(folded.animated());
        assertEquals(0.0D, folded.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame settled = state.frames(List.of("3"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS).getFirst();
        assertEquals("3", settled.character());
        assertFalse(settled.animated());
    }

    @Test
    void adjacentDigitDetectionWrapsInBothDirections() {
        SplitFlapDisplay display = new SplitFlapDisplay(1);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        long start = 1_800_000_000L;
        state.frames(List.of("0"), start);
        assertTrue(state.frames(List.of("9"), start).getFirst().animated());
        assertFalse(state.frames(List.of("9"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS).getFirst().animated());

        long reverseStart = start + 200_000_000L;
        assertTrue(state.frames(List.of("0"), reverseStart).getFirst().animated());
        assertFalse(state.frames(List.of("0"),
            reverseStart + SplitFlapDisplay.FLIP_DURATION_NANOS).getFirst().animated());
    }

    @Test
    void lettersAndNonSequentialDigitsUseTwelveAlphanumericFlips() {
        assertEquals(12, SplitFlapDisplay.RANDOM_FLIP_COUNT);
        assertEquals(SplitFlapDisplay.FLIP_DURATION_NANOS * 12L,
            SplitFlapDisplay.RANDOM_SEQUENCE_DURATION_NANOS);
        SplitFlapDisplay display = new SplitFlapDisplay(1);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        long start = 2_000_000_000L;
        state.frames(List.of("A"), start);

        SplitFlapDisplay.SlotFrame started = state.frames(List.of("Z"), start).getFirst();
        assertEquals("A", started.character());
        assertTrue(started.animated());
        assertEquals(1.0D, started.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame randomCharacter = state.frames(List.of("Z"),
            start + SplitFlapDisplay.FLIP_DURATION_NANOS * 3L / 4L).getFirst();
        assertTrue(randomCharacter.character().matches("[0-9A-Z]"));
        assertTrue(randomCharacter.animated());
        assertEquals(0.5D, randomCharacter.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame finalFold = state.frames(List.of("Z"),
            start + SplitFlapDisplay.RANDOM_SEQUENCE_DURATION_NANOS
                - SplitFlapDisplay.FLIP_DURATION_NANOS / 2L).getFirst();
        assertEquals("Z", finalFold.character());
        assertTrue(finalFold.animated());
        assertEquals(0.0D, finalFold.verticalFactor(), 0.0001D);

        SplitFlapDisplay.SlotFrame settled = state.frames(List.of("Z"),
            start + SplitFlapDisplay.RANDOM_SEQUENCE_DURATION_NANOS).getFirst();
        assertEquals("Z", settled.character());
        assertFalse(settled.animated());

        state.frames(List.of("1"), start + 2_000_000_000L);
        long nonSequentialStart = start + 2_000_000_000L;
        SplitFlapDisplay.SlotFrame nonSequentialDigit = state.frames(List.of("8"),
            nonSequentialStart).getFirst();
        assertTrue(nonSequentialDigit.animated());
        SplitFlapDisplay.SlotFrame randomDigitTransition = state.frames(List.of("8"),
            nonSequentialStart + SplitFlapDisplay.FLIP_DURATION_NANOS * 3L / 4L)
            .getFirst();
        assertTrue(randomDigitTransition.character().matches("[0-9A-Z]"));
    }

    @Test
    void changedSlotsStartFromLeftToRightAtTwoTenthsIntervals() {
        SplitFlapDisplay display = new SplitFlapDisplay(
            3, SplitFlapDisplay.Alignment.LEFT);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        long start = 4_000_000_000L;
        state.frames(List.of("A", "B", "C"), start);

        List<SplitFlapDisplay.SlotFrame> first = state.frames(
            List.of("X", "Y", "Z"), start);
        assertTrue(first.get(0).animated());
        assertEquals("B", first.get(1).character());
        assertFalse(first.get(1).animated());
        assertEquals("C", first.get(2).character());
        assertFalse(first.get(2).animated());

        List<SplitFlapDisplay.SlotFrame> second = state.frames(
            List.of("X", "Y", "Z"), start + SplitFlapDisplay.SLOT_STAGGER_NANOS);
        assertTrue(second.get(0).animated());
        assertTrue(second.get(1).animated());
        assertEquals("C", second.get(2).character());
        assertFalse(second.get(2).animated());

        List<SplitFlapDisplay.SlotFrame> third = state.frames(
            List.of("X", "Y", "Z"), start + 2 * SplitFlapDisplay.SLOT_STAGGER_NANOS);
        assertTrue(third.get(2).animated());
    }

    @Test
    void unchangedSlotsNeverAnimate() {
        SplitFlapDisplay display = new SplitFlapDisplay(3);
        SplitFlapDisplay.AnimationState state = display.createAnimationState();
        List<String> value = List.of("A", "1", "-");
        state.frames(value, 3_000_000_000L);
        for (SplitFlapDisplay.SlotFrame frame : state.frames(value, 4_000_000_000L)) {
            assertFalse(frame.animated());
        }
    }
}
