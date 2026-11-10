package cn.or15.cargoverse.shop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemVendingMachinePurchaseServiceTest {
    @Test
    void manufacturerModifierIsAppliedBeforeCurrencyRounding() {
        assertEquals(270L, ItemVendingMachinePurchaseService.roundedPrice(
            100.0D, 3, 0.9D));
        assertEquals(2L, ItemVendingMachinePurchaseService.roundedPrice(
            1.0D, 3, 0.5D));
    }
}
