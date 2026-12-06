package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoLevel;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;

public final class CargoShippingLicense {
    private CargoShippingLicense() {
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
        var tiers = PlayerProfileDefinitionReloadListener.INSTANCE.get().license().levels();
        PlayerProfileDefinition.LicenseLevel current = tiers.getFirst();
        PlayerProfileDefinition.LicenseLevel next = null;
        for (int i = 0; i < tiers.size(); i++) {
            var tier = tiers.get(i);
            if (safeScore >= tier.requiredExperience()) {
                current = tier;
                next = i + 1 < tiers.size() ? tiers.get(i + 1) : null;
            }
        }
        if (next == null) {
            return new Progress(current.level(), "", safeScore, 1.0D, 0);
        }
        int span = Math.max(1, next.requiredExperience() - current.requiredExperience());
        int progressScore = Math.max(0, safeScore - current.requiredExperience());
        return new Progress(current.level(), next.level(), safeScore,
            Math.min(1.0D, progressScore / (double) span), next.requiredExperience() - safeScore);
    }

    public record Progress(String currentLevel, String nextLevel, int score, double progressRatio, int remainingScore) {
    }
}
