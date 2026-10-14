package cn.or15.cargoverse.trademap;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapMarkerNamesTest {
    @Test
    void trimsAndRemovesControlCharactersWithoutSplittingUnicode() {
        assertEquals("North Gate", TradeMapMarkerNames.normalizeName("  North\n Gate  "));
        assertEquals(64, TradeMapMarkerNames.normalizeName("x".repeat(80)).length());
        assertEquals("x".repeat(63), TradeMapMarkerNames.normalizeName("x".repeat(63) + "😀"));
        assertEquals("", TradeMapMarkerNames.normalizeName(null));
    }
}
