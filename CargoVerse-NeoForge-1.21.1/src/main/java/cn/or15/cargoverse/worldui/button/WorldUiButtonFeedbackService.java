package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.network.WorldUiButtonPressPacket;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Objects;

/** Broadcasts a short-lived visual pulse only for declared button components. */
public final class WorldUiButtonFeedbackService {
    public static void broadcast(ServerLevel level, WorldUiTargetSnapshot target,
                                 WorldUiResolvedHit hit) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(hit, "hit");
        WorldUiButtonKey key = new WorldUiButtonKey(
            level.dimension().location(), target.definitionId(),
            target.controllerPos(), hit.surface().id(),
            hit.region().elementId());
        if (WorldUiButtonRegistry.GLOBAL.get(key).isEmpty()) return;
        PacketDistributor.sendToPlayersTrackingChunk(level,
            new ChunkPos(target.controllerPos()),
            new WorldUiButtonPressPacket(key));
    }

    private WorldUiButtonFeedbackService() {
    }
}
