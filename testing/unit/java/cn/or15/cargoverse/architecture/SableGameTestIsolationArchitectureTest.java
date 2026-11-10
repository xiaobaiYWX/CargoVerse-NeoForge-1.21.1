package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SableGameTestIsolationArchitectureTest {
    private static final Pattern GAME_TEST = Pattern.compile("@GameTest\\(([^)]*)\\)");
    private static final Pattern BATCH = Pattern.compile("batch\\s*=\\s*\"([^\"]+)\"");
    private static final Pattern BEFORE_BATCH = Pattern.compile("@BeforeBatch\\(batch\\s*=\\s*\"([^\"]+)\"\\)");
    private static final Pattern AFTER_BATCH = Pattern.compile("@AfterBatch\\(batch\\s*=\\s*\"([^\"]+)\"\\)");

    @Test
    void eachSableGameTestRunsInItsOwnBatch() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("testing/gametest/java/cn/or15/cargoverse/blockentity");
        Set<String> batches = new HashSet<>();
        int gameTestCount = 0;

        for (String sourceName : Set.of("CargoDockingGameTests.java", "RotaryDockingGameTests.java",
                "MassTrimPhysicsGameTests.java", "../rail/CargoRailGameTests.java")) {
            String source = Files.readString(root.resolve(sourceName));
            assertTrue(source.contains("SableTestHelper.spawnSubLevel("),
                sourceName + " no longer creates Sable fixtures and should leave this isolation set");
            Matcher tests = GAME_TEST.matcher(source);
            while (tests.find()) {
                gameTestCount++;
                Matcher batch = BATCH.matcher(tests.group(1));
                assertTrue(batch.find(), sourceName + " contains a Sable GameTest without an explicit batch");
                if (sourceName.contains("CargoRailGameTests") && !batch.group(1).startsWith("sable_")) {
                    gameTestCount--;
                    continue; // Placement and power tests in the same file do not create physical fixtures.
                }
                assertTrue(tests.group(1).matches("(?s).*setupTicks\\s*=\\s*[1-9][0-9]*.*"),
                    sourceName + " contains a Sable GameTest without a post-cleanup setup window");
                assertTrue(batches.add(batch.group(1)),
                    "Sable GameTests share batch '" + batch.group(1) + "' and may run concurrently");
            }
        }

        assertEquals(gameTestCount, batches.size());
        assertTrue(gameTestCount > 0, "No Sable GameTests were discovered");

        String cleanupSource = Files.readString(root.resolve("SableGameTestIsolation.java"));
        Set<String> preparedBatches = collectBatches(BEFORE_BATCH, cleanupSource);
        Set<String> cleanedBatches = new HashSet<>();
        Matcher cleanupMethods = AFTER_BATCH.matcher(cleanupSource);
        while (cleanupMethods.find()) {
            assertTrue(cleanedBatches.add(cleanupMethods.group(1)),
                "Sable batch has duplicate cleanup: " + cleanupMethods.group(1));
        }
        assertEquals(batches, cleanedBatches,
            "Every isolated Sable GameTest batch must remove its sub-level fixtures afterward");
        assertEquals(batches, preparedBatches,
            "Every isolated Sable GameTest batch must remove persisted fixtures before it starts");
        assertTrue(cleanupSource.contains("container.processSubLevelRemovals()"),
            "Fixture cleanup must flush Sable's queued sub-level removals before the next batch");
    }

    private static Set<String> collectBatches(Pattern pattern, String source) {
        Set<String> batches = new HashSet<>();
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            assertTrue(batches.add(matcher.group(1)), "Duplicate batch hook: " + matcher.group(1));
        }
        return batches;
    }
}
