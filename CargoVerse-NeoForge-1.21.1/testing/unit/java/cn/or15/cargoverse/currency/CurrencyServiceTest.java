package cn.or15.cargoverse.currency;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CurrencyServiceTest {
    @Test
    void physicalInstrumentsUseOnlyTheVoidByteAbbreviation() {
        assertEquals("VB", CurrencyService.displayAbbreviation(
            CurrencyService.DEFAULT_CURRENCY_ID));
    }

    @Test
    void generalTextRetainsTheFullCurrencyName() {
        assertEquals("虚空字节（VB）", CurrencyService.displayName(
            CurrencyService.DEFAULT_CURRENCY_ID));
    }
}
