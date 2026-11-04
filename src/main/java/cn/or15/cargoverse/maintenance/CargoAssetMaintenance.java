package cn.or15.cargoverse.maintenance;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Budgeted wall-clock inactivity sampling. Invalid contents/equipment never start a timer. */
public final class CargoAssetMaintenance {
    private static final int OBSERVATION_BUDGET = 128;
    private static final long MILLIS_PER_DAY = 86_400_000L;

    private CargoAssetMaintenance() {}

    public static void observe(MinecraftServer server) {
        // Give persisted Sable structures time to register before the first observation.
        if (server.getTickCount() < 1200) return;
        var level = server.overworld();
        var data = CargoInstanceRepository.get(level);
        long now = System.currentTimeMillis();
        long unloadedRetention = CargoVerseConfig.cargoUnloadedRetentionDays() * MILLIS_PER_DAY;
        long offlineRetention = CargoVerseConfig.cargoOwnerOfflineRetentionDays() * MILLIS_PER_DAY;
        for (var asset : data.pollMaintenance(OBSERVATION_BUDGET)) {
            // Lost starter equipment remains registered until its owner deletes it.
            if (asset.starterContainer() || "building".equals(asset.status())) continue;
            if (data.isRemovalPending(asset.containerId())) continue;
            var physical = asset.physical();
            var target = CargoRemovalHelper.targetLevel(server, physical);
            // Missing physical metadata alone is not evidence of an unloaded structure.
            boolean unloaded = physical != null && (target == null
                || !CargoPhysicsAdapters.current().isContainerLoaded(target, physical));
            boolean online = server.getPlayerList().getPlayer(asset.ownerId()) != null;
            var activity = data.observeActivity(asset.containerId(), now, unloaded, online);
            if (!activity.expired(now, unloadedRetention, offlineRetention)) continue;
            if (asset.hasCargo()) {
                PlayerCareerStatisticsSavedData.get(level).recordCargoLoss(
                    asset.ownerId(), asset.load().units());
            }
            CargoRemovalHelper.enqueue(level, asset.containerId());
            PlayerShippingStyleSavedData.get(level).discardPendingLeg(asset.ownerId(), asset.containerId());
            CargoVerseMod.LOGGER.info("Queued frozen container asset {} for removal (unloadedSince={}, ownerLastOnline={})",
                asset.containerId(), activity.unloadedSince(), activity.ownerLastOnline());
        }
    }

    // Capture even sessions shorter than a full budgeted asset scan.
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { recordOnline(event); }
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { recordOnline(event); }

    private static void recordOnline(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CargoInstanceRepository.get(player.serverLevel()).recordOwnerOnline(
                player.getUUID(), System.currentTimeMillis());
        }
    }
}
