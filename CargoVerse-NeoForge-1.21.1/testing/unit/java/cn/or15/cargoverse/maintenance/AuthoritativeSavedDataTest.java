package cn.or15.cargoverse.maintenance;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AuthoritativeSavedDataTest {
    @TempDir Path dataDirectory;

    @Test
    void unreadableFileIsNeverReplacedButMissingLedgerCanBeCreated() throws Exception {
        SharedConstants.tryDetectVersion();
        var storage = new DimensionDataStorage(dataDirectory.toFile(), DataFixers.getDataFixer(), RegistryAccess.EMPTY);
        var factory = new SavedData.Factory<>(Ledger::new, (tag, registries) -> new Ledger());
        var corrupt = dataDirectory.resolve("corrupt.dat");
        byte[] original = { 31, (byte) 139, 0, 0 };
        Files.write(corrupt, original);

        assertNull(storage.get(factory, "corrupt"));
        assertThrows(IllegalStateException.class,
            () -> AuthoritativeSavedData.create(storage, dataDirectory, factory, "corrupt"));
        Ledger created = AuthoritativeSavedData.create(storage, dataDirectory, factory, "fresh");
        created.setDirty();
        storage.save();
        IOUtilities.waitUntilIOWorkerComplete();

        assertArrayEquals(original, Files.readAllBytes(corrupt));
        assertTrue(Files.isRegularFile(dataDirectory.resolve("fresh.dat")));
    }

    private static final class Ledger extends SavedData {
        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            return tag;
        }
    }
}
