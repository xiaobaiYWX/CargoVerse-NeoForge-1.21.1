package cn.or15.vstrade.trade;

public final class CargoTypePriceMultipliers {
    private CargoTypePriceMultipliers() {
    }

    public static double multiplierFor(String raw, String cargoType) {
        String key = CargoType.normalize(cargoType);
        if (CargoType.NONE.id().equals(key)) {
            return 1.0D;
        }

        for (String token : safe(raw).split("[,\\n\\r]+")) {
            String part = token.trim();
            if (part.isBlank()) {
                continue;
            }
            String[] pieces = part.split("[:=]", 2);
            if (pieces.length != 2 || !key.equals(CargoType.normalize(pieces[0]))) {
                continue;
            }
            try {
                return Math.max(0.0D, Double.parseDouble(pieces[1].trim()));
            } catch (NumberFormatException ignored) {
                return 1.0D;
            }
        }
        return 1.0D;
    }

    public static String normalize(String raw, int maxLength) {
        String value = safe(raw);
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
