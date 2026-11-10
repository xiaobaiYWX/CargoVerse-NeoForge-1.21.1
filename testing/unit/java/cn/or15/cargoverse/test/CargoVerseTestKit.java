package cn.or15.cargoverse.test;

import org.junit.jupiter.api.Assertions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Shared source-tree assertions for CargoVerse unit and architecture tests. */
public final class CargoVerseTestKit {
    private CargoVerseTestKit() {
    }

    public static Path projectRoot() {
        String configured = System.getProperty("cargoverse.projectDir");
        Assertions.assertNotNull(configured, "Gradle must provide cargoverse.projectDir");
        return Path.of(configured);
    }

    public static List<Path> javaSources(Predicate<Path> filter) throws IOException {
        Path sourceRoot = projectRoot().resolve("src/main/java");
        try (Stream<Path> paths = Files.walk(sourceRoot)) {
            return paths.filter(path -> path.toString().endsWith(".java"))
                .filter(filter)
                .toList();
        }
    }

    public static String read(Path path) throws IOException {
        return Files.readString(path);
    }
}
