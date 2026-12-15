package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.network.CargoOwnershipOutlinesPacket;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CargoOwnershipOutlines {
    public static final int RANGE = 32;
    public static final int UPDATE_INTERVAL_TICKS = 10;

    private CargoOwnershipOutlines() {}

    public static boolean isActive(Player player) {
        return CargoInfoAccess.isHoldingPda(player) && !player.isSpectator();
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if ((server.getTickCount() + player.getId()) % UPDATE_INTERVAL_TICKS != 0) continue;
            var snapshot = nearby(player);
            if (snapshot != null) PacketDistributor.sendToPlayer(player, snapshot);
        }
    }

    static CargoOwnershipOutlinesPacket nearby(ServerPlayer player) {
        if (!isActive(player)) return null;

        var level = player.serverLevel();
        var dimension = level.dimension().location();
        var repository = CargoInstanceRepository.get(level);
        var physics = CargoPhysicsAdapters.current();
        var viewer = TradeMapWorldPosition.project(level, player.position());
        String dimensionId = dimension.toString();
        var outlines = new LinkedHashSet<UUID>();
        var area = AABB.ofSize(viewer, 2 * RANGE, 2 * RANGE, 2 * RANGE);

        for (long id : physics.containersIntersecting(level, area)) {
            var asset = repository.peekOwnedById(player.getUUID(), id);
            if (asset == null || !asset.isActive() || repository.isRemovalPending(id)) continue;
            var physical = asset.physical();
            if (physical == null || !"sable".equals(physical.physicsProvider())
                || !dimensionId.equals(physical.dimensionId()) || !physics.isContainerLoaded(level, physical)) continue;
            outlines.add(UUID.fromString(physical.physicsId()));
            if (outlines.size() >= CargoOwnershipOutlinesPacket.MAX_BOXES) break;
        }
        return new CargoOwnershipOutlinesPacket(dimension, List.copyOf(outlines));
    }
}
