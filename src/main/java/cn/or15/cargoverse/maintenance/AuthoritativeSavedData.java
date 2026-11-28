package cn.or15.cargoverse.maintenance;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;

/** An unreadable authoritative ledger must never be replaced by a new one. */
public final class AuthoritativeSavedData {
    private AuthoritativeSavedData() {}

    public static <T extends SavedData> T get(ServerLevel level, SavedData.Factory<T> factory, String name) {
        var server = level.getServer();
        var storage = server.overworld().getDataStorage();
        T data = storage.get(factory, name);
        return data != null ? data : create(storage, server.getWorldPath(LevelResource.ROOT).resolve("data"), factory, name);
    }

    static <T extends SavedData> T create(DimensionDataStorage storage, Path dataDirectory,
                                          SavedData.Factory<T> factory, String name) {
        // Vanilla also returns null when the reader throws or the file cannot be opened.
        Path path = dataDirectory.resolve(name + ".dat");
        if (!Files.notExists(path)) {
            throw new IllegalStateException("Could not load CargoVerse ledger " + path
                + ". Keep the original file and check the preceding load error before reopening the world.");
        }
        T data = factory.constructor().get();
        storage.set(name, data);
        return data;
    }
}
