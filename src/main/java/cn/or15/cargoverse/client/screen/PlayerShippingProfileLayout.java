package cn.or15.cargoverse.client.screen;

/**
 * Native-pixel layout for the player shipping profile book.
 *
 * <p>The book texture's top-left corner is the book-space origin. Each page
 * region also defines its own content-space origin at that region's top-left
 * corner, so page content never needs to know the screen position of the
 * centered book.</p>
 */
public final class PlayerShippingProfileLayout {
    public static final int BOOK_WIDTH = 361;
    public static final int BOOK_HEIGHT = 256;

    public static final int CHAPTER_TAB_X = -24;
    public static final int CHAPTER_TAB_Y = 29;
    public static final int CHAPTER_TAB_START_WIDTH = 25;
    public static final int CHAPTER_TAB_CENTRAL_WIDTH = 13;
    public static final int CHAPTER_TAB_END_WIDTH = 12;
    public static final int CHAPTER_TAB_WIDTH =
        CHAPTER_TAB_START_WIDTH + CHAPTER_TAB_CENTRAL_WIDTH
            + CHAPTER_TAB_END_WIDTH;
    public static final int CHAPTER_TAB_HEIGHT = 29;
    public static final int CHAPTER_TAB_STEP_Y = 31;
    public static final int CHAPTER_TAB_HOVER_EXTENSION = 5;
    public static final int CHAPTER_TAB_SELECTED_EXTENSION = 20;

    public static final int TRADE_MAP_TAB_X = 320;
    public static final int TRADE_MAP_TAB_Y = 12;
    public static final int TRADE_MAP_TAB_WIDTH = 32;
    public static final int TRADE_MAP_TAB_HEIGHT = 120;

    public static final int PAGE_ARROW_WIDTH = 14;
    public static final int PAGE_ARROW_HEIGHT = 18;
    public static final int PREVIOUS_PAGE_ARROW_X = 18;
    public static final int NEXT_PAGE_ARROW_X = 329;
    public static final int PAGE_ARROW_Y = 216;

    public static final int PAGE_BACKGROUND_X = 27;
    public static final int PAGE_BACKGROUND_Y = 12;
    public static final int PAGE_BACKGROUND_WIDTH = 293;
    public static final int PAGE_BACKGROUND_HEIGHT = 222;
    public static final int PAGE_TURN_SPINE_X = 174;
    public static final int PAGE_TURN_OFFSET_Y = -22;

    public static final PageRegion LEFT_PAGE =
        new PageRegion(36, 20, 130, 200);
    public static final PageRegion RIGHT_PAGE =
        new PageRegion(183, 20, 130, 200);

    private PlayerShippingProfileLayout() {
    }

    public static int chapterTabY(int chapterIndex) {
        return CHAPTER_TAB_Y + chapterIndex * CHAPTER_TAB_STEP_Y;
    }

    /**
     * A page's safe drawing area in book-local pixels.
     */
    public record PageRegion(int x, int y, int width, int height) {
        public PageRegion {
            if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > BOOK_WIDTH || y + height > BOOK_HEIGHT) {
                throw new IllegalArgumentException(
                    "Page region must remain inside the book texture");
            }
        }

        public int screenX(int bookLeft, int localX) {
            return bookLeft + x + localX;
        }

        public int screenY(int bookTop, int localY) {
            return bookTop + y + localY;
        }
    }
}
