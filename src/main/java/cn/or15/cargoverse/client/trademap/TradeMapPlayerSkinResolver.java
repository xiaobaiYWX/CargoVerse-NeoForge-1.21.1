package cn.or15.cargoverse.client.trademap;

import com.mojang.authlib.GameProfile;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;

/** Resolves trade-point owner skins without blocking the render thread. */
final class TradeMapPlayerSkinResolver {
    private static final UUID FALLBACK_OWNER = new UUID(0L, 0L);
    private static final int MAX_PENDING_SKINS = 512;
    private static final Map<UUID, CompletableFuture<PlayerSkin>> PENDING =
        new LinkedHashMap<>();

    private TradeMapPlayerSkinResolver() {
    }

    static PlayerSkin resolve(UUID ownerId) {
        UUID safeOwner = ownerId == null ? FALLBACK_OWNER : ownerId;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() != null) {
            PlayerInfo player = minecraft.getConnection()
                .getPlayerInfo(safeOwner);
            if (player != null) return player.getSkin();
        }

        CompletableFuture<PlayerSkin> pending = PENDING.get(safeOwner);
        if (pending == null && ownerId != null) {
            if (PENDING.size() >= MAX_PENDING_SKINS) PENDING.clear();
            pending = minecraft.getSkinManager().getOrLoad(
                new GameProfile(safeOwner, ""));
            PENDING.put(safeOwner, pending);
        }
        PlayerSkin loaded = pending == null || !pending.isDone()
            || pending.isCompletedExceptionally()
            ? null : pending.getNow(null);
        return loaded == null ? DefaultPlayerSkin.get(safeOwner) : loaded;
    }
}
