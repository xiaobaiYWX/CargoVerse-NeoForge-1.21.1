package cn.or15.vstrade.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class VsBridgeConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue enableQueryCache;
    public static final ModConfigSpec.BooleanValue cacheClaimQueries;
    public static final ModConfigSpec.BooleanValue cacheBroadQueries;
    public static final ModConfigSpec.BooleanValue cacheStrictQueries;
    public static final ModConfigSpec.BooleanValue vanillaNaturalSpawnerNearestPlayer;
    public static final ModConfigSpec.BooleanValue vanillaChunkMapSpawningDistance;
    public static final ModConfigSpec.BooleanValue coarseShipyardCollisionGuard;
    public static final ModConfigSpec.BooleanValue optimizeSquaredDistanceMountedLookup;
    public static final ModConfigSpec.BooleanValue optimizeEntityDraggerServerPosition;
    public static final ModConfigSpec.BooleanValue vanillaTargetingConditionsDistance;
    public static final ModConfigSpec.BooleanValue allowCreativePlayersForNaturalSpawning;
    public static final ModConfigSpec.BooleanValue guardAlexEntityCollideUnloadedChunks;
    public static final ModConfigSpec.IntValue savedDataCleanupIntervalTicks;
    public static final ModConfigSpec.IntValue tradePointCargoStatsRetentionDays;
    public static final ModConfigSpec.IntValue cargoOrphanRetentionDays;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("vsQueries");
        enableQueryCache = builder
            .comment("Enable the pack-specific per-tick cache for VS bridge queries.")
            .define("enableQueryCache", true);
        cacheClaimQueries = builder
            .comment("Cache shipyard and claim lookups for the current server tick.")
            .define("cacheClaimQueries", true);
        cacheBroadQueries = builder
            .comment("Cache broad-phase ship intersection lookups for the current server tick.")
            .define("cacheBroadQueries", true);
        cacheStrictQueries = builder
            .comment("Cache strict entity/player on-ship checks for the current server tick.")
            .define("cacheStrictQueries", true);
        builder.pop();

        builder.push("vsPatches");
        vanillaNaturalSpawnerNearestPlayer = builder
            .comment("Use vanilla euclidean distance for NaturalSpawner nearest-player checks instead of VS ship-aware distance.")
            .define("vanillaNaturalSpawnerNearestPlayer", true);
        vanillaChunkMapSpawningDistance = builder
            .comment("Use vanilla euclidean distance for ChunkMap spawning-distance checks instead of VS ship-aware distance.")
            .define("vanillaChunkMapSpawningDistance", true);
        coarseShipyardCollisionGuard = builder
            .comment("Short-circuit VS unloaded-ship collision checks when the entity bounding box is outside all shipyard chunks.")
            .define("coarseShipyardCollisionGuard", true);
        optimizeSquaredDistanceMountedLookup = builder
            .comment("Avoid repeated ship-mounted lookup work inside VS squaredDistanceToInclShips.")
            .define("optimizeSquaredDistanceMountedLookup", true);
        optimizeEntityDraggerServerPosition = builder
            .comment("Avoid repeated dragging-information lookups inside VS EntityDragger.serversidePosition.")
            .define("optimizeEntityDraggerServerPosition", true);
        vanillaTargetingConditionsDistance = builder
            .comment("Use vanilla euclidean distance for TargetingConditions entity checks instead of VS ship-aware distance.")
            .define("vanillaTargetingConditionsDistance", true);
        allowCreativePlayersForNaturalSpawning = builder
            .comment("Allow creative-mode players to count as valid nearby players for natural spawning checks. Useful for pack testing worlds.")
            .define("allowCreativePlayersForNaturalSpawning", true);
        guardAlexEntityCollideUnloadedChunks = builder
            .comment("When Alex Caves ac_collide would touch unloaded chunks during player movement, short-circuit that collision step to avoid server stalls while chunk generation catches up.")
            .define("guardAlexEntityCollideUnloadedChunks", true);
        builder.pop();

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
        builder.pop();

        SPEC = builder.build();
    }

    private VsBridgeConfig() {
    }

    public static boolean enableQueryCache() {
        return enableQueryCache.get();
    }

    public static boolean cacheClaimQueries() {
        return enableQueryCache() && cacheClaimQueries.get();
    }

    public static boolean cacheBroadQueries() {
        return enableQueryCache() && cacheBroadQueries.get();
    }

    public static boolean cacheStrictQueries() {
        return enableQueryCache() && cacheStrictQueries.get();
    }

    public static boolean vanillaNaturalSpawnerNearestPlayer() {
        return vanillaNaturalSpawnerNearestPlayer.get();
    }

    public static boolean vanillaChunkMapSpawningDistance() {
        return vanillaChunkMapSpawningDistance.get();
    }

    public static boolean coarseShipyardCollisionGuard() {
        return coarseShipyardCollisionGuard.get();
    }

    public static boolean optimizeSquaredDistanceMountedLookup() {
        return optimizeSquaredDistanceMountedLookup.get();
    }

    public static boolean optimizeEntityDraggerServerPosition() {
        return optimizeEntityDraggerServerPosition.get();
    }

    public static boolean vanillaTargetingConditionsDistance() {
        return vanillaTargetingConditionsDistance.get();
    }

    public static boolean allowCreativePlayersForNaturalSpawning() {
        return allowCreativePlayersForNaturalSpawning.get();
    }

    public static boolean guardAlexEntityCollideUnloadedChunks() {
        return guardAlexEntityCollideUnloadedChunks.get();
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
}
