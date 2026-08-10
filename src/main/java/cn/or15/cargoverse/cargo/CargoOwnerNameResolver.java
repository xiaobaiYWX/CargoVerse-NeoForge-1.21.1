package cn.or15.cargoverse.cargo;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class CargoOwnerNameResolver {
    private CargoOwnerNameResolver() {
    }

    public static String resolve(ServerLevel level, String ownerId) {
        String raw = ownerId == null ? "" : ownerId.trim();
        if (raw.isBlank()) {
            return "-";
        }

        UUID playerId;
        try {
            playerId = UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return raw;
        }

        MinecraftServer server = level == null ? null : level.getServer();
        if (server == null) {
            return raw;
        }
        ServerPlayer onlinePlayer = server.getPlayerList().getPlayer(playerId);
        if (onlinePlayer != null) {
            return onlinePlayer.getGameProfile().getName();
        }
        if (server.getProfileCache() != null) {
            return server.getProfileCache().get(playerId)
                .map(GameProfile::getName)
                .filter(name -> name != null && !name.isBlank())
                .orElse(raw);
        }
        return raw;
    }
}
