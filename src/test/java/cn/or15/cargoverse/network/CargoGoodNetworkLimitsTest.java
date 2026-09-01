package cn.or15.cargoverse.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class CargoGoodNetworkLimitsTest {
    @Test
    void malformedCountsAreRejectedInsteadOfTruncated() {
        assertThrows(IllegalArgumentException.class,
            () -> CargoGoodNetworkLimits.goodsCount(-1));
        assertThrows(IllegalArgumentException.class,
            () -> CargoGoodNetworkLimits.goodsCount(Integer.MAX_VALUE));
    }
}
