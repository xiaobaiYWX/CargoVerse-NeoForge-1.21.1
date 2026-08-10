package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoLevel;

import java.util.List;

public final class CargoShippingLicense {
    private static final List<Tier> TIERS = List.of(
        new Tier("S", 0),
        new Tier("M", 100),
        new Tier("L", 200),
        new Tier("X", 400),
        new Tier("XL", 800)
    );

    private CargoShippingLicense() {
    }

    public static int scoreForCargoLevel(String cargoLevel) {
        return switch (CargoLevel.normalize(cargoLevel)) {
            case "S" -> 10;
            case "M" -> 25;
            case "L" -> 50;
            case "X" -> 100;
            case "XL" -> 200;
            case "SP" -> 150;
            default -> 0;
        };
    }

    public static boolean canPurchase(String licenseLevel, String cargoLevel) {
        String required = CargoLevel.normalize(cargoLevel);
        if ("SP".equals(required)) {
            return false;
        }
        return levelRank(licenseLevel) >= levelRank(required);
    }

    private static int levelRank(String level) {
        return switch (CargoLevel.normalize(level)) {
            case "S" -> 0;
            case "M" -> 1;
            case "L" -> 2;
            case "X" -> 3;
            case "XL" -> 4;
            default -> -1;
        };
    }

    public static Progress progress(int score) {
        int safeScore = Math.max(0, score);
        Tier current = TIERS.getFirst();
        Tier next = null;
        for (int i = 0; i < TIERS.size(); i++) {
            Tier tier = TIERS.get(i);
            if (safeScore >= tier.requiredScore()) {
                current = tier;
                next = i + 1 < TIERS.size() ? TIERS.get(i + 1) : null;
            }
        }
        if (next == null) {
            return new Progress(current.name(), "", safeScore, 1.0D, 0);
        }
        int span = Math.max(1, next.requiredScore() - current.requiredScore());
        int progressScore = Math.max(0, safeScore - current.requiredScore());
        return new Progress(current.name(), next.name(), safeScore, Math.min(1.0D, progressScore / (double) span), next.requiredScore() - safeScore);
    }

    private record Tier(String name, int requiredScore) {
    }

    public record Progress(String currentLevel, String nextLevel, int score, double progressRatio, int remainingScore) {
    }
}
