package cn.or15.cargoverse.client.worldui;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiTextureAtlasTest {
    @Test void atlasScopeDoesNotChangeScreensOrOtherModsTextures() {
        assertTrue(WorldUiTextureAtlas.eligible(ResourceLocation.parse("cargoverse:textures/gui/instruments/compass/compass_dial.png")));
        assertTrue(WorldUiTextureAtlas.eligible(ResourceLocation.parse("minecraft:textures/misc/white.png")));
        assertFalse(WorldUiTextureAtlas.eligible(ResourceLocation.parse("other:textures/gui/instruments/test.png")));
        assertFalse(WorldUiTextureAtlas.eligible(ResourceLocation.parse("cargoverse:textures/gui/player_shipping_profile/book.png")));
    }

    @Test void atlasSourcesCoverOriginalAssetsWithoutChangingTheirNames() throws Exception {
        Path assets = Path.of(System.getProperty("cargoverse.projectDir"), "src/main/resources/assets/cargoverse");
        try (var reader = Files.newBufferedReader(assets.resolve("atlases/world_ui.json"))) {
            var sources = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sources");
            assertEquals(3, sources.size());
            int covered = 0;
            for (var entry : sources) {
                var source = entry.getAsJsonObject();
                if (!source.get("type").getAsString().equals("minecraft:directory")) continue;
                String directory = source.get("source").getAsString();
                String prefix = source.get("prefix").getAsString();
                Path base = assets.resolve("textures").resolve(directory);
                try (var paths = Files.walk(base)) {
                    for (Path file : paths.filter(p -> p.toString().endsWith(".png")).toList()) {
                        String relative = base.relativize(file).toString().replace('\\', '/');
                        String original = "textures/" + directory + "/" + relative;
                        var texture = ResourceLocation.fromNamespaceAndPath("cargoverse", original);
                        assertTrue(WorldUiTextureAtlas.eligible(texture));
                        assertEquals(ResourceLocation.fromNamespaceAndPath("cargoverse",
                            prefix + relative.substring(0, relative.length() - 4)), WorldUiTextureAtlas.spriteId(texture));
                        covered++;
                    }
                }
            }
            assertTrue(covered > 0, "Original instrument and border assets must be stitched");
            assertEquals("minecraft:misc/white", sources.get(2).getAsJsonObject().get("resource").getAsString());
            assertEquals(ResourceLocation.parse("minecraft:misc/white"),
                WorldUiTextureAtlas.spriteId(ResourceLocation.parse("minecraft:textures/misc/white.png")));
        }
    }
}
