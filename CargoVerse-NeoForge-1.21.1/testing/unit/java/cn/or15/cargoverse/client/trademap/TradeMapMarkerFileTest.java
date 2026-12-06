package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapMarkerFileTest {
    private static final int MAGIC = 0x43565445;

    @Test
    void roundTripsPayloadBehindSharedHeader(@TempDir Path directory) {
        Path file = directory.resolve("markers.cache");

        assertTrue(TradeMapMarkerFile.write(file, MAGIC, 2, "test",
            output -> output.writeInt(42)));
        AtomicInteger loaded = new AtomicInteger();
        TradeMapMarkerFile.read(file, MAGIC, 2, "test",
            input -> loaded.set(input.readInt()));

        assertEquals(42, loaded.get());
    }

    @Test
    void deletesCacheWhenVersionChanges(@TempDir Path directory) {
        Path file = directory.resolve("markers.cache");
        assertTrue(TradeMapMarkerFile.write(file, MAGIC, 1, "test",
            output -> output.writeInt(42)));

        TradeMapMarkerFile.read(file, MAGIC, 2, "test",
            input -> {
                throw new AssertionError("Incompatible payload must not be read");
            });

        assertFalse(Files.exists(file));
    }
}
