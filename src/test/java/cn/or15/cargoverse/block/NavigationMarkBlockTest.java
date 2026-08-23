package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class NavigationMarkBlockTest {
    @Test
    void lowestBlockIsTheMainAnchor() {
        assertEquals(0, NavigationMarkBlock.Part.MAIN.offset());
        assertEquals(1, NavigationMarkBlock.Part.MIDDLE.offset());
        assertEquals(2, NavigationMarkBlock.Part.UPPER.offset());
    }

    @Test
    void serializedPartNamesMatchBlockstateVariants() {
        assertEquals("main", NavigationMarkBlock.Part.MAIN.getSerializedName());
        assertEquals("middle", NavigationMarkBlock.Part.MIDDLE.getSerializedName());
        assertEquals("upper", NavigationMarkBlock.Part.UPPER.getSerializedName());
    }

    @Test
    void navigationNamesAreTrimmedBoundedAndControlCharacterFree() {
        assertEquals("North Gate", NavigationMarkBlockEntity.normalizeName(
            "  North\n Gate  "));
        assertEquals(64, NavigationMarkBlockEntity.normalizeName(
            "x".repeat(80)).length());
    }

    @Test
    void onlyOwnerMayEditClaimedNavigationMark() {
        UUID owner = UUID.fromString("50a339e6-7632-4c38-9d48-19432143ddc3");
        UUID visitor = UUID.fromString("6731f109-1d7f-4b9c-80a7-e31217cd265d");

        assertTrue(NavigationMarkBlockEntity.mayEdit(null, visitor));
        assertTrue(NavigationMarkBlockEntity.mayEdit(owner, owner));
        assertFalse(NavigationMarkBlockEntity.mayEdit(owner, visitor));
    }
}
