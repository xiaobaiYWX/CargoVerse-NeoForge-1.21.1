package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationArchitectureTest {
    @Test void commonNavigationHasNoClientDependencyOrForcedChunkLoading() throws Exception {
        for (var source : CargoVerseTestKit.javaSources(path -> path.toString().replace('\\', '/')
            .contains("/navigation/"))) {
            String text = CargoVerseTestKit.read(source);
            assertFalse(text.contains("net.minecraft.client."), source.toString());
            assertFalse(text.contains("cargoverse.client."), source.toString());
            assertFalse(text.contains(".getChunk("), "Navigation must not force-load chunks: " + source);
        }
    }

    @Test void renderingMixinsStayClientOnlyAndWeakIndexValuesDoNotRetainWorlds() throws Exception {
        var root = CargoVerseTestKit.projectRoot();
        var configuration = JsonParser.parseString(CargoVerseTestKit.read(root.resolve(
            "src/main/resources/cargoverse.mixins.json"))).getAsJsonObject();
        for (String name : new String[]{"NavigationGuidePhaseMixin", "NavigationKineticPhaseMixin",
            "NavigationKineticRendererMixin", "NavigationRotatingInstanceMixin"}) {
            assertTrue(configuration.getAsJsonArray("client").asList().stream()
                .anyMatch(entry -> entry.getAsString().equals("create." + name)));
            assertFalse(configuration.getAsJsonArray("mixins").asList().stream()
                .anyMatch(entry -> entry.getAsString().equals("create." + name)));
        }
        String index = CargoVerseTestKit.read(root.resolve(
            "src/main/java/cn/or15/cargoverse/navigation/NavigationKineticSourceIndex.java"));
        assertFalse(index.contains("KineticBlockEntity"));
        assertFalse(index.contains("import net.minecraft.world.level.Level"));
        assertFalse(index.contains("KineticNetwork"));
    }
}
