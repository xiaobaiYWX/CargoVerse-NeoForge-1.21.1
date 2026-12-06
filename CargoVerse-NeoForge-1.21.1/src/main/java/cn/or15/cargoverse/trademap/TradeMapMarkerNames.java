package cn.or15.cargoverse.trademap;

/** Shared wire/storage-safe names for the single beacon tower and map markers. */
public final class TradeMapMarkerNames {
    public static final int MAX_NAME_LENGTH = 64;

    public static String normalizeName(String value) {
        if (value == null) return "";
        StringBuilder result = new StringBuilder(Math.min(value.length(), MAX_NAME_LENGTH));
        value.codePoints().filter(codePoint -> !Character.isISOControl(codePoint))
            .forEach(codePoint -> {
                if (result.length() + Character.charCount(codePoint) <= MAX_NAME_LENGTH) {
                    result.appendCodePoint(codePoint);
                }
            });
        return result.toString().strip();
    }

    private TradeMapMarkerNames() {}
}
