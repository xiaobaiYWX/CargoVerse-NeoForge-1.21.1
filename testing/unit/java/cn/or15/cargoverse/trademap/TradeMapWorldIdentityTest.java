package cn.or15.cargoverse.trademap;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

final class TradeMapWorldIdentityTest {
    @Test
    void sameWorldAndSeedProduceSameFilesystemSafeFingerprint() {
        UUID worldId = UUID.fromString("0b2c2538-a0a4-44c2-b937-193e7c296654");
        String first = TradeMapWorldIdentity.fromWorld(worldId, 123456789L);
        String repeated = TradeMapWorldIdentity.fromWorld(worldId, 123456789L);

        assertEquals(first, repeated);
        assertEquals(TradeMapWorldIdentity.FINGERPRINT_LENGTH, first.length());
        assertEquals(first, TradeMapWorldIdentity.sanitize(first));
    }

    @Test
    void equalSeedsInDifferentWorldsProduceDifferentCacheIdentities() {
        assertNotEquals(TradeMapWorldIdentity.fromWorld(
                UUID.fromString("5ea3c253-92b4-4aea-88dd-a597c551106d"), 1L),
            TradeMapWorldIdentity.fromWorld(
                UUID.fromString("847f3bb5-e2e3-4018-b617-7ce84cc36066"), 1L));
    }

    @Test
    void differentSeedsInTheSameWorldProduceDifferentCacheIdentities() {
        UUID worldId = UUID.fromString("51fc267f-03cf-4846-b5cd-ce81dd0966c3");
        assertNotEquals(TradeMapWorldIdentity.fromWorld(worldId, 1L),
            TradeMapWorldIdentity.fromWorld(worldId, 2L));
    }

    @Test
    void rejectsNonHexNetworkValues() {
        assertEquals("", TradeMapWorldIdentity.sanitize("../../another-world"));
    }
}
