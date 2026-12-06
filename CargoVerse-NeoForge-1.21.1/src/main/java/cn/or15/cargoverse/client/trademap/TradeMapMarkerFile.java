package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Shared versioning, invalidation and atomic replacement for marker caches. */
final class TradeMapMarkerFile {
    private TradeMapMarkerFile() {
    }

    static boolean write(Path file, int magic, int version,
                         String description, IoAction<DataOutputStream> writer) {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                output.writeInt(magic);
                output.writeInt(version);
                writer.accept(output);
            }
            moveReplacing(temporary, file);
            return true;
        } catch (IOException exception) {
            CargoVerseMod.LOGGER.warn("Unable to save trade-map {} markers {}",
                description, file, exception);
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupException) {
                CargoVerseMod.LOGGER.debug("Unable to remove temporary marker cache {}",
                    temporary, cleanupException);
            }
            return false;
        }
    }

    static void read(Path file, int magic, int version,
                     String description, IoAction<DataInputStream> reader) {
        if (!Files.isRegularFile(file)) return;
        boolean incompatible = false;
        try (DataInputStream input = new DataInputStream(
            new BufferedInputStream(Files.newInputStream(file)))) {
            if (input.readInt() != magic || input.readInt() != version) {
                incompatible = true;
            } else {
                reader.accept(input);
            }
        } catch (IOException exception) {
            CargoVerseMod.LOGGER.warn("Unable to load trade-map {} markers {}",
                description, file, exception);
        }
        if (incompatible) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException exception) {
                CargoVerseMod.LOGGER.warn(
                    "Unable to remove incompatible trade-map {} cache {}",
                    description, file, exception);
            }
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @FunctionalInterface
    interface IoAction<T> {
        void accept(T value) throws IOException;
    }
}
