
package cn.or15.cargoverse.playertrade;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Only this save's player records are candidates; the UUID cache supplies their names, not extra players. */
public final class LocalPlayerProfiles {
    public static Optional<GameProfile> resolve(MinecraftServer server, String reference) {
        var cache = server.getProfileCache();
        if (cache == null) return Optional.empty();
        return resolveRecorded(reference,server.getWorldPath(LevelResource.PLAYER_DATA_DIR),cache::get);
    }

    static Optional<GameProfile> resolveRecorded(String reference, Path directory,
        Function<UUID, Optional<GameProfile>> cachedName) {
        String query = PlayerTradeManager.normalizeName(reference);
        if (query.isBlank()) return Optional.empty();
        try (var records = Files.newDirectoryStream(directory,"*.dat")) {
            for (Path record : records) {
                if (!Files.isRegularFile(record)) continue;
                String filename = record.getFileName().toString();
                UUID id;
                try { id = UUID.fromString(filename.substring(0,filename.length()-4)); }
                catch (IllegalArgumentException ignored) { continue; }
                var profile = cachedName.apply(id);
                if (profile.isPresent() && (query.equalsIgnoreCase(profile.get().getName())
                    || query.equalsIgnoreCase(id.toString()))) return profile;
            }
        } catch (IOException ignored) {
            // No local records means no result. There is no alternate lookup.
        }
        return Optional.empty();
    }
    private LocalPlayerProfiles() {}
}
