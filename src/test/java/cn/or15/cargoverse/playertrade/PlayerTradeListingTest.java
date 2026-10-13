package cn.or15.cargoverse.playertrade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PlayerTradeListingTest {
    @Test
    void depositsBlendIntegrityByUnitCount() {
        PlayerTradeListing listing = new PlayerTradeListing(
            "cargoverse:agriculture/test", 40, 100, 0.5D,
            10, 12, true, true);
        PlayerTradeListing updated = listing.deposit(60, 1.0D);
        assertEquals(100, updated.units());
        assertEquals(0.8D, updated.averageIntegrity(), 1.0E-9D);
    }

    @Test
    void withdrawalsPreserveAverageAndEmptyStockResetsIt() {
        PlayerTradeListing listing = new PlayerTradeListing(
            "cargoverse:agriculture/test", 50, 100, 0.62D,
            10, 12, true, true);
        assertEquals(0.62D, listing.withdraw(20).averageIntegrity(), 1.0E-9D);
        assertEquals(1.0D, listing.withdraw(50).averageIntegrity(), 1.0E-9D);
    }

    @Test
    void rejectedDepositDoesNotPartiallyFillInventory() {
        PlayerTradeListing listing = new PlayerTradeListing(
            "cargoverse:agriculture/test", 4_990, 100, 0.75D,
            10, 12, true, true);
        assertEquals(listing, listing.deposit(11, 1.0D));
    }

    @Test
    void purchaseAndSalePricesAreIndependent() {
        PlayerTradeListing listing = PlayerTradeListing.defaults(
            "cargoverse:agriculture/test", 10);
        PlayerTradeListing configured = listing.withConfiguration(100,
            25, 4, true, true);
        assertEquals(25, configured.purchasePrice());
        assertEquals(4, configured.salePrice());
    }
}
