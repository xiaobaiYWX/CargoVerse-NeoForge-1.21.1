package cn.or15.cargoverse.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CargoVerseConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue savedDataCleanupIntervalTicks;
    public static final ModConfigSpec.IntValue tradePointCargoStatsRetentionDays;
    public static final ModConfigSpec.IntValue cargoOrphanRetentionDays;
    public static final ModConfigSpec.IntValue invalidCargoRetentionDays;
    public static final ModConfigSpec.IntValue inactiveCargoRetentionDays;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("savedDataCleanup");
        savedDataCleanupIntervalTicks = builder
            .comment("Interval between SavedData orphan cleanup passes. Default: 12000 ticks (10 minutes).")
            .defineInRange("cleanupIntervalTicks", 12000, 1200, 240000);
        tradePointCargoStatsRetentionDays = builder
            .comment("Days to retain inactive per-cargo-definition economy statistics. Set to 0 to disable this cleanup.")
            .defineInRange("tradePointCargoStatsRetentionDays", 90, 0, 36500);
        cargoOrphanRetentionDays = builder
            .comment("Days to retain unmatched cargo runtime or metadata records before deleting them. Set to 0 to disable automatic deletion.")
            .defineInRange("cargoOrphanRetentionDays", 7, 0, 36500);
        invalidCargoRetentionDays = builder
            .comment("Real-world days to retain invalid cargo before removing its physical structure and saved data. Set to 0 to disable this cleanup.")
            .defineInRange("invalidCargoRetentionDays", 7, 0, 36500);
        inactiveCargoRetentionDays = builder
            .comment("Real-world days to retain cargo in a non-active, non-invalid status before removing its physical structure and saved data. Set to 0 to disable this cleanup.")
            .defineInRange("inactiveCargoRetentionDays", 14, 0, 36500);
        builder.pop();

        SPEC = builder.build();
    }

    private CargoVerseConfig() {
    }

    public static int savedDataCleanupIntervalTicks() {
        return savedDataCleanupIntervalTicks.get();
    }

    public static int tradePointCargoStatsRetentionDays() {
        return tradePointCargoStatsRetentionDays.get();
    }

    public static int cargoOrphanRetentionDays() {
        return cargoOrphanRetentionDays.get();
    }

    public static int invalidCargoRetentionDays() {
        return invalidCargoRetentionDays.get();
    }

    public static int inactiveCargoRetentionDays() {
        return inactiveCargoRetentionDays.get();
    }
}
