package cn.or15.cargoverse.worldui.action;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/** Fully revalidated server context. Handlers must still enforce their domain rules. */
public record WorldUiActionContext(ServerLevel level, ServerPlayer player,
                                   BlockPos clickedPart,
                                   WorldUiController controller,
                                   WorldUiResolvedHit resolvedHit) {
    public WorldUiActionContext {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(clickedPart, "clickedPart");
        Objects.requireNonNull(controller, "controller");
        Objects.requireNonNull(resolvedHit, "resolvedHit");
    }
}
