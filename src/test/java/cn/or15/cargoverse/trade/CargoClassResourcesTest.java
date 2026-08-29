package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CargoClassResourcesTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot().resolve("src/main/resources");
    private static final Path ASSETS = ROOT.resolve("assets/cargoverse");
    private static final List<String> REMOVED = List.of("ore", "wood", "stone", "fuel_resource", "textile",
        "security", "component", "chemical", "construction", "structural_module", "supplies", "medical",
        "luxury", "data", "experimental");

    @Test
    void allClassTexturesMatchV3DimensionsAndHaveNoLegacyCopies() throws Exception {
        for (CargoClass cargoClass : CargoClass.values()) {
            var image = ImageIO.read(ASSETS.resolve(cargoClass.decalTexturePath()).toFile());
            assertNotNull(image, cargoClass.id());
            assertEquals(cargoClass.decalWidth(), image.getWidth(), cargoClass.id());
            assertEquals(cargoClass.decalHeight(), image.getHeight(), cargoClass.id());
            assertFalse(Files.exists(ASSETS.resolve("textures/block/decal/" + cargoClass.id() + ".png")));
        }
        try (var files = Files.list(ASSETS.resolve("textures/block/decal/cargo_class"))) {
            assertEquals(24L, files.filter(path -> path.toString().endsWith(".png")).count());
        }
        var oldDirectory = ASSETS.resolve("textures/gui/cargo_type");
        if (Files.exists(oldDirectory)) {
            try (var files = Files.walk(oldDirectory)) {
                assertEquals(0L, files.filter(Files::isRegularFile).count());
            }
        }
    }

    @Test
    void everyClassHasCompleteBlockItemPhysicsAndLanguageResources() throws Exception {
        for (CargoClass cargoClass : CargoClass.values()) {
            String id = "decal_" + cargoClass.decalId();
            String texture = "cargoverse:block/decal/cargo_class/" + cargoClass.id();
            var variants = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
            assertEquals(12, variants.size());
            for (int size = 1; size <= 3; size++) {
                var model = json(ASSETS.resolve("models/block/" + id + "/" + id + "_" + size + "x" + size + ".json"));
                assertEquals(texture, model.getAsJsonObject("textures").get("decal").getAsString());
                var face = model.getAsJsonArray("elements").get(0).getAsJsonObject();
                var from = face.getAsJsonArray("from");
                var to = face.getAsJsonArray("to");
                double width = to.get(0).getAsDouble() - from.get(0).getAsDouble();
                double height = to.get(1).getAsDouble() - from.get(1).getAsDouble();
                assertEquals(cargoClass.decalWidth() / (double) cargoClass.decalHeight(), width / height, 0.00001);
            }
            assertEquals(texture, json(ASSETS.resolve("models/item/" + id + ".json"))
                .getAsJsonObject("textures").get("layer0").getAsString());
            assertEquals(0.0D, json(ROOT.resolve("data/cargoverse/physics_block_properties/" + id + ".json"))
                .getAsJsonObject("properties").get("sable:mass").getAsDouble());
            for (String language : List.of("zh_cn", "en_us")) {
                assertTrue(json(ASSETS.resolve("lang/" + language + ".json")).has("block.cargoverse." + id));
            }
        }
    }

    @Test
    void obsoleteTypeSpecificResourcesAndTemplateReferencesAreGone() throws Exception {
        for (String id : REMOVED) {
            assertFalse(Files.exists(ASSETS.resolve("blockstates/decal_" + id + ".json")));
            assertFalse(Files.exists(ASSETS.resolve("models/item/decal_" + id + ".json")));
            assertFalse(Files.exists(ASSETS.resolve("textures/block/decal/" + id + ".png")));
            assertFalse(Files.exists(ROOT.resolve("data/cargoverse/physics_block_properties/decal_" + id + ".json")));
        }
        Set<String> removedBlocks = REMOVED.stream().map(id -> "cargoverse:decal_" + id).collect(Collectors.toSet());
        try (var paths = Files.walk(ROOT.resolve("data/cargoverse/structure"))) {
            for (var path : paths.filter(file -> file.toString().endsWith(".nbt")).toList()) {
                try (var input = Files.newInputStream(path)) {
                    checkTags(NbtIo.readCompressed(input, NbtAccounter.create(16L * 1024 * 1024)), removedBlocks);
                }
            }
        }
    }

    @Test
    void allLocalDecalTextureReferencesResolve() throws Exception {
        try (var files = Files.walk(ASSETS.resolve("models"))) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                var textures = json(file).getAsJsonObject("textures");
                if (textures == null) continue;
                for (var entry : textures.entrySet()) {
                    String texture = entry.getValue().getAsString();
                    if (texture.startsWith("cargoverse:block/decal/")) {
                        assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.substring("cargoverse:".length()) + ".png")),
                            file + " references missing texture " + texture);
                    }
                }
            }
        }
    }

    private static void checkTags(Tag tag, Set<String> removed) {
        if (tag instanceof StringTag string) assertFalse(removed.contains(string.getAsString()), string.getAsString());
        else if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) checkTags(compound.get(key), removed);
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) checkTags(child, removed);
        }
    }

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
