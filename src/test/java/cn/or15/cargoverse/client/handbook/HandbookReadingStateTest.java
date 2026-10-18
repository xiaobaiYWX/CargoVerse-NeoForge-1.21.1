package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HandbookReadingStateTest {
    @Test void linksReplaceArticleAndRefreshPreservesOnlyCurrentBookmark() {
        var reader = new HandbookReadingState();
        var first = ResourceLocation.parse("test:containers/first");
        var second = ResourceLocation.parse("test:containers/second");
        reader.open(first); reader.update(4, new HandbookLayout.Anchor(20, 3));
        reader.open(second);
        assertEquals(second, reader.current().id());
        assertEquals(0, reader.current().page());
        assertNull(reader.current().anchor());
        reader.update(2, new HandbookLayout.Anchor(10, 1));
        var refreshed = new HandbookReadingState(); refreshed.restore(reader.position());
        assertEquals(second, refreshed.current().id());
        assertEquals(2, refreshed.current().page());
        assertEquals(new HandbookLayout.Anchor(10, 1), refreshed.current().anchor());
        reader.home();
        assertTrue(refreshed.isOpen()); assertFalse(reader.isOpen());
        refreshed.home(); assertFalse(refreshed.isOpen());
        assertNull(refreshed.position().current());
    }

    @Test void openingCurrentEntryKeepsItsReadingPosition() {
        var state = new HandbookReadingState();
        state.open(ResourceLocation.parse("test:containers/first"));
        state.update(4, new HandbookLayout.Anchor(20, 3));
        var current = state.position(); state.open(state.current().id());
        assertEquals(current, state.position());
    }

    @Test void returningHomeAfterSeveralLinksDoesNotReopenPreviousArticles() {
        var state = new HandbookReadingState();
        for (int i = 0; i < 100; i++) state.open(ResourceLocation.parse("test:containers/a" + i));
        state.home();
        assertFalse(state.isOpen());
        state.restore(state.position());
        assertFalse(state.isOpen());
        state.restore(null);
        assertFalse(state.isOpen());
    }
}
