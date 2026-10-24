package cn.or15.cargoverse.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CargoVerseConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue savedDataCleanupIntervalTicks;
    public static final ModConfigSpec.IntValue tradePointCargoStatsRetentionDays;
    public static final ModConfigSpec.IntValue cargoUnloadedRetentionDays;
    public static final ModConfigSpec.IntValue cargoOwnerOfflineRetentionDays;
    public static final ModConfigSpec.DoubleValue dockingLinearCapacityPerConnector;
    public static final ModConfigSpec.DoubleValue dockingAngularCapacityPerConnector;
    public static final ModConfigSpec.IntValue dockingOverloadGraceTicks;
    public static final ModConfigSpec.IntValue playerTradePointMaxPerOwner;
    public static final ModConfigSpec.IntValue playerTradeLogisticsRange;
    public static final ModConfigSpec.IntValue playerTradeLogisticsWorkPerTick;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("playerTradePoint");
        playerTradePointMaxPerOwner = builder
            .comment("Maximum registered player trade-point cores per owner UUID across all dimensions. Unloaded, paused and vehicle-mounted cores still count. Existing registered cores are retained when lowering this limit.")
            .defineInRange("maxPerOwner", 3, 1, Integer.MAX_VALUE);
        playerTradeLogisticsRange = builder.comment("Maximum logistics tunnel blocks along the shortest path from an activated management core.")
            .defineInRange("logisticsRange", 32, 1, 128);
        playerTradeLogisticsWorkPerTick = builder
            .comment("Shared logistics rebuild work budget per server tick, across networks and dimensions. Units cover candidate visits, tunnel active-state updates and task dispatch checks. Does not limit ordinary inventory transfers. Use /cargoverse logistics to measure before tuning.")
            .defineInRange("logisticsWorkPerTick", 512, 16, 65536);
        builder.pop();

        builder.push("savedDataCleanup");
        savedDataCleanupIntervalTicks = builder
            .comment("Interval between SavedData orphan cleanup passes. Default: 12000 ticks (10 minutes).")
            .defineInRange("cleanupIntervalTicks", 12000, 1200, 240000);
        tradePointCargoStatsRetentionDays = builder
            .comment("Days to retain inactive per-cargo-definition economy statistics. Set to 0 to disable this cleanup.")
            .defineInRange("tradePointCargoStatsRetentionDays", 90, 0, 36500);
        cargoUnloadedRetentionDays = builder
            .comment("Real-world days a container structure remains unloaded before deleting the whole asset, contents included. 0 disables this criterion.")
            .defineInRange("cargoUnloadedRetentionDays", 30, 0, 36500);
        cargoOwnerOfflineRetentionDays = builder
            .comment("Real-world days without an owner online record before deleting the whole container asset. 0 disables this criterion.")
            .defineInRange("cargoOwnerOfflineRetentionDays", 90, 0, 36500);
        builder.pop();

        builder.push("cargoDockingOverload");
        dockingLinearCapacityPerConnector = builder
            .comment("Equivalent linear force capacity contributed by each geometrically valid cargo docking connector.")
            .defineInRange("linearCapacityPerConnector", 100000.0D, 1.0D, Double.MAX_VALUE);
        dockingAngularCapacityPerConnector = builder
            .comment("Equivalent angular torque capacity contributed by each geometrically valid cargo docking connector.")
            .defineInRange("angularCapacityPerConnector", 100000.0D, 1.0D, Double.MAX_VALUE);
        dockingOverloadGraceTicks = builder
            .comment("Game ticks to ignore joint impulses after the twelve-tick docking alignment completes.")
            .defineInRange("graceTicks", 2, 0, 200);
        builder.pop();

        SPEC = builder.build();
    }

    private CargoVerseConfig() {
    }

    public static int playerTradePointMaxPerOwner() {
        return playerTradePointMaxPerOwner.get();
    }

    public static int savedDataCleanupIntervalTicks() {
        return savedDataCleanupIntervalTicks.get();
    }

    public static int tradePointCargoStatsRetentionDays() {
        return tradePointCargoStatsRetentionDays.get();
    }

    public static int cargoUnloadedRetentionDays() { return cargoUnloadedRetentionDays.get(); }

    public static int cargoOwnerOfflineRetentionDays() { return cargoOwnerOfflineRetentionDays.get(); }

    public static double dockingLinearCapacityPerConnector() {
        return dockingLinearCapacityPerConnector.get();
    }

    public static double dockingAngularCapacityPerConnector() {
        return dockingAngularCapacityPerConnector.get();
    }

    public static int dockingOverloadGraceTicks() {
        return dockingOverloadGraceTicks.get();
    }
}
