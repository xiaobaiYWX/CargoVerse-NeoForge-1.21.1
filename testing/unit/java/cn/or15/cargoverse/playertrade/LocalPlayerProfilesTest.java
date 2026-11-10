package cn.or15.cargoverse.playertrade;

import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.server.players.GameProfileCache;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LocalPlayerProfilesTest {
    @TempDir Path temporary;
    private GameProfileCache cache(AtomicInteger externalRequests) {
        return new GameProfileCache((names,callback) -> {
            externalRequests.incrementAndGet();
            fail("Authorization tried to query an external profile repository");
        },temporary.resolve("usercache.json").toFile());
    }
    @Test void resolvesRecordedOfflineProfilesByCaseInsensitiveNameAndUuidWithoutNetwork() throws Exception {
        var requests = new AtomicInteger();
        var cache = cache(requests);
        var joined = new GameProfile(UUID.randomUUID(),"LocalPlayer");
        cache.add(joined);
        var directory = Files.createDirectory(temporary.resolve("playerdata"));
        Files.createFile(directory.resolve(joined.getId()+".dat"));
        assertEquals(Optional.of(joined),LocalPlayerProfiles.resolveRecorded(" localPLAYER ",directory,cache::get));
        assertEquals(Optional.of(joined),LocalPlayerProfiles.resolveRecorded(joined.getId().toString(),directory,cache::get));
        assertEquals(0,requests.get());
    }
    @Test void cachedLookupArtifactsAndForeignProfilesAreNotEvidenceOfJoining() throws Exception {
        var requests = new AtomicInteger();
        var cache = cache(requests);
        var fabricated = new GameProfile(UUID.randomUUID(),"123");
        var foreign = new GameProfile(UUID.randomUUID(),"NotFromThisSave");
        cache.add(fabricated); cache.add(foreign);
        var directory = Files.createDirectory(temporary.resolve("playerdata"));
        for (var profile : new GameProfile[]{fabricated,foreign}) {
            assertTrue(LocalPlayerProfiles.resolveRecorded(profile.getName(),directory,cache::get).isEmpty());
            assertTrue(LocalPlayerProfiles.resolveRecorded(profile.getId().toString(),directory,cache::get).isEmpty());
        }
        assertTrue(LocalPlayerProfiles.resolveRecorded("anything_else",directory,cache::get).isEmpty());
        assertEquals(0,requests.get());
    }
    @Test void missingNameCacheDoesNotInventAProfileForAnExistingPlayerFile() throws Exception {
        var requests = new AtomicInteger();
        var cache = cache(requests);
        var id = UUID.randomUUID();
        var directory = Files.createDirectory(temporary.resolve("playerdata"));
        Files.createFile(directory.resolve(id+".dat"));
        assertTrue(LocalPlayerProfiles.resolveRecorded("ForgottenName",directory,cache::get).isEmpty());
        assertTrue(LocalPlayerProfiles.resolveRecorded(id.toString(),directory,cache::get).isEmpty());
        assertEquals(0,requests.get());
    }
    @Test void malformedBackupAndDirectoryEntriesAreIgnoredWithoutOpeningNbt() throws Exception {
        var directory = Files.createDirectory(temporary.resolve("playerdata"));
        Files.createFile(directory.resolve("not_a_uuid.dat"));
        Files.createFile(directory.resolve(UUID.randomUUID()+".dat_old"));
        Files.createDirectory(directory.resolve(UUID.randomUUID()+".dat"));
        var lookups = new AtomicInteger();
        assertTrue(LocalPlayerProfiles.resolveRecorded("Unknown",directory,id -> {
            lookups.incrementAndGet(); return Optional.empty();
        }).isEmpty());
        assertEquals(0,lookups.get());
        assertTrue(LocalPlayerProfiles.resolveRecorded("",directory,id -> { fail(); return Optional.empty(); }).isEmpty());
        assertTrue(LocalPlayerProfiles.resolveRecorded("Unknown",temporary.resolve("missing"),id -> Optional.empty()).isEmpty());
    }
}
