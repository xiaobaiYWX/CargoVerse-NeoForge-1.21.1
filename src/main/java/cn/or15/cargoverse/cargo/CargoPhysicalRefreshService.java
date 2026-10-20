package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Reconciles all state derived into an already-generated physical container:
 * mass-placeholder values, physics mass/inertia, and cargo decals.
 */
public final class CargoPhysicalRefreshService {
    private static final int REFRESH_BUDGET_PER_TICK = 8;
    /** One second; repeated transactions keep moving this trailing edge. */
    static final long TRANSACTION_DEBOUNCE_TICKS = 20L;
    private static final Map<MinecraftServer, CargoPhysicalRefreshSchedule> SCHEDULES =
        new WeakHashMap<>();

    private CargoPhysicalRefreshService() {}

    /**
     * Persists the request immediately but delays execution so a burst of small
     * trades for the same container produces one physical rebuild.
     */
    public static void scheduleAfterTransaction(ServerLevel level,
                                                CargoContainerInstance asset) {
        if (level == null || asset == null || asset.physical() == null) return;
        CargoInstanceRepository.get(level).queuePhysicalRefresh(asset.containerId());
        schedule(level.getServer()).defer(asset.containerId(), level.getGameTime(),
            TRANSACTION_DEBOUNCE_TICKS);
    }

    public static void refreshOrQueue(ServerLevel level,
                                      CargoContainerInstance asset) {
        if (level == null || asset == null || asset.physical() == null) return;
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        if (repository.isRemovalPending(asset.containerId())) {
            repository.completePhysicalRefresh(asset.containerId());
            return;
        }
        if(asset.load().isQuarantined()) {
            // Keep the last physical mass and decals; unknown content is not an empty cargo.
            repository.completePhysicalRefresh(asset.containerId());
            return;
        }
        // Derived-state maintenance must not wake frozen assets just to refresh mass/decals.
        if (!CargoPhysicsAdapters.current().isContainerLoaded(level, asset.physical())) {
            repository.queuePhysicalRefresh(asset.containerId());
            return;
        }
        CargoPhysicalMassService.RefreshResult mass =
            CargoPhysicalMassService.refresh(level, asset);
        CargoPhysicalAppearanceService.RefreshResult appearance =
            CargoPhysicalAppearanceService.refresh(level, asset);
        if (!mass.retry()
            && Double.compare(asset.container().emptyMass(), mass.containerMass()) != 0) {
            asset = asset.withContainer(asset.container().withEmptyMass(
                mass.containerMass()));
            repository.save(asset);
        }
        if (mass.retry() || appearance.retry()) {
            repository.queuePhysicalRefresh(asset.containerId());
        } else {
            repository.completePhysicalRefresh(asset.containerId());
        }
        if (appearance.conflicts() > 0) {
            CargoVerseMod.LOGGER.warn(
                "Skipped {} occupied decal slots while refreshing cargo container {}",
                appearance.conflicts(), asset.containerId());
        }
    }

    public static void tick(MinecraftServer server) {
        if (server == null) return;
        CargoInstanceRepository authority = CargoInstanceRepository.get(server.overworld());
        CargoPhysicalRefreshSchedule schedule = schedule(server);
        long currentTick = server.overworld().getGameTime();
        for (long id : authority.pollPendingPhysicalRefreshes(REFRESH_BUDGET_PER_TICK)) {
            if (!schedule.isReady(id, currentTick)) continue;
            schedule.complete(id);
            CargoContainerInstance asset = authority.findById(id);
            if (asset == null || asset.physical() == null) {
                authority.completePhysicalRefresh(id);
                continue;
            }
            ResourceLocation dimensionId = ResourceLocation.tryParse(
                asset.physical().dimensionId());
            ServerLevel level = dimensionId == null ? null : server.getLevel(
                ResourceKey.create(Registries.DIMENSION, dimensionId));
            if (level != null) refreshOrQueue(level, asset);
        }
    }

    private static CargoPhysicalRefreshSchedule schedule(MinecraftServer server) {
        synchronized (SCHEDULES) {
            return SCHEDULES.computeIfAbsent(server,
                ignored -> new CargoPhysicalRefreshSchedule());
        }
    }
}
