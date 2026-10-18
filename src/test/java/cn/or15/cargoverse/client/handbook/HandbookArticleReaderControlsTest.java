package cn.or15.cargoverse.client.handbook;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class HandbookArticleReaderControlsTest {
    @Test void pageNumbersStayOnTheOuterEdgesAndDoNotOverlapBack() {
        assertEquals(0, HandbookArticleReader.pageNumberX(0, 42));
        assertEquals(88, HandbookArticleReader.pageNumberX(1, 42));
        for (int width : new int[] { 30, 42, 60 }) {
            int left = HandbookArticleReader.backX(0, width);
            int right = HandbookArticleReader.backX(1, width);
            assertEquals(width + HandbookArticleReader.BACK_GAP, left);
            assertEquals(HandbookArticleReader.pageNumberX(1, width) - HandbookArticleReader.BACK_GAP,
                right + HandbookArticleReader.BACK_SIZE);
            assertTrue(left + HandbookArticleReader.BACK_SIZE <= HandbookLayout.WIDTH);
            assertTrue(right >= 0);
        }
    }

    @Test void onlyTheIconBesideEachPageNumberIsInteractive() {
        for (int side = 0; side < 2; side++) {
            int x = HandbookArticleReader.backX(side, 42);
            assertTrue(HandbookArticleReader.isBackAt(side, 42, x, 190));
            assertTrue(HandbookArticleReader.isBackAt(side, 42, x + 9.99, 199.99));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, x + 10, 190));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, x - 0.01, 190));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, x, 200));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, x, 189.99));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, HandbookArticleReader.pageNumberX(side, 42), 190));
            assertFalse(HandbookArticleReader.isBackAt(side, 42, 99, 190));
        }
    }

    @Test void backArtworkUsesItsNativeSize() throws Exception {
        var image = ImageIO.read(Path.of("src/main/resources/assets/cargoverse/textures/gui/player_shipping_profile/encyclopedia/back_button.png").toFile());
        assertNotNull(image);
        assertEquals(HandbookArticleReader.BACK_SIZE, image.getWidth());
        assertEquals(HandbookArticleReader.BACK_SIZE, image.getHeight());
    }
}
