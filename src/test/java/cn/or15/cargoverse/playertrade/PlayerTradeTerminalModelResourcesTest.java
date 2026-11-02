package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.client.renderer.PlayerTradeAreaMarkerModels;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeTerminalModelResourcesTest {
    @Test void biologicalRendererBodyIsRegisteredAsAStandaloneModelBeforeBaking() {
        var registered = new java.util.HashSet<net.minecraft.client.resources.model.ModelResourceLocation>();
        cn.or15.cargoverse.client.CargoVerseClient.onRegisterAdditionalModels(
            new net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional(registered));
        var body = net.minecraft.client.resources.model.ModelResourceLocation.standalone(
            net.minecraft.resources.ResourceLocation.parse("cargoverse:block/player_bio_packer/body"));
        assertTrue(registered.contains(body), "A blockstate reference alone does not bake the renderer's standalone model");
    }

    @Test void everyRenderedMarkerPartIsIncludedInTheBakingManifest() throws Exception {
        var registered = PlayerTradeAreaMarkerModels.modelLocations();
        assertEquals(PlayerTradeAreaType.values().length * 5, registered.size());
        assertEquals(registered.size(), new java.util.HashSet<>(registered).size());
        for (var type : PlayerTradeAreaType.values()) {
            var parts = PlayerTradeAreaMarkerModels.parts(type);
            assertEquals(5, parts.size());
            for (int i = 0; i < parts.size(); i++) {
                var id = parts.get(i);
                String part = i == 0 ? "rotor_core" : "arm_" + (i - 1);
                assertEquals("block/player_trade_area_marker/"
                    + type.name().toLowerCase(java.util.Locale.ROOT) + "/" + part, id.getPath());
                assertTrue(registered.contains(id), "Rendered partial missing from baking manifest: " + id);
                var variant = model(id.getPath().substring("block/".length()));
                var parent = variant.get("parent").getAsString();
                model(parent.substring("cargoverse:block/".length()));
                String texture = variant.getAsJsonObject("textures").get("marker").getAsString();
                assertNotNull(getClass().getClassLoader().getResource("assets/cargoverse/textures/"
                    + texture.substring("cargoverse:".length()) + ".png"), texture);
            }
        }
    }

    @Test void biologicalBodyAndItemHaveValidLocalTextureAndVanillaBounds() throws Exception {
        for(String path:java.util.List.of("player_bio_packer/body","player_bio_packer/item")) {
            var body=model(path);
            assertEquals("cargoverse:block/player_bio_packer",body.getAsJsonObject("textures").get("2").getAsString());
            assertFalse(body.has("groups"));
            for(var raw:body.getAsJsonArray("elements")) {
                for(String field:java.util.List.of("from","to")) for(var coordinate:raw.getAsJsonObject().getAsJsonArray(field))
                    assertTrue(coordinate.getAsDouble()>=-16 && coordinate.getAsDouble()<=32,path+" exceeds vanilla model bounds");
            }
        }
        assertNotNull(getClass().getClassLoader().getResource("assets/cargoverse/textures/block/player_bio_packer.png"));
    }

    @Test void warehouseMastAndGreenMarkerReuseBoundedSharedGeometry() throws Exception {
        var body = model("player_trade_inventory_terminal/body");
        assertFalse(body.getAsJsonObject("display").has("on_shelf"));
        boolean mast = false;
        for (var raw : body.getAsJsonArray("elements")) {
            var element = raw.getAsJsonObject();
            for (String key : java.util.List.of("from", "to")) for (var value : element.getAsJsonArray(key))
                assertTrue(value.getAsDouble() >= -16 && value.getAsDouble() <= 32, "Warehouse vertex exceeds vanilla bounds");
            mast |= element.get("from").toString().equals("[23,16,23]")
                && element.get("to").toString().equals("[25,32,25]");
        }
        assertTrue(mast, "Warehouse source mast missing or baked one block too high");
        for (String part : java.util.List.of("rotor_core", "arm_0", "arm_1", "arm_2", "arm_3")) {
            var variant = model("player_trade_area_marker/management/" + part);
            assertEquals("cargoverse:block/player_trade_area_marker/" + part, variant.get("parent").getAsString());
            assertEquals("cargoverse:block/player_management_area_marker", variant.getAsJsonObject("textures").get("marker").getAsString());
        }
        assertNotNull(getClass().getClassLoader().getResource("assets/cargoverse/textures/block/player_management_area_marker.png"));
    }

    @Test void receiverUsesTheNewSelfContainedModelAndMatchingActiveTextureSlots() throws Exception {
        var off = model("player_trade_vault_receiver_off");
        var on = model("player_trade_vault_receiver_on");
        assertFalse(off.has("parent"), "Export-local parent must not escape into project resources");
        assertFalse(off.has("format_version"));
        assertEquals("minecraft:cutout", off.get("render_type").getAsString());
        assertEquals(8, off.getAsJsonArray("elements").size());
        assertEquals("[32,32]", off.getAsJsonArray("texture_size").toString());
        assertFalse(off.getAsJsonObject("display").has("on_shelf"), "Unsupported 1.21.1 display context");
        for (String context : java.util.List.of("thirdperson_righthand", "thirdperson_lefthand",
            "firstperson_righthand", "firstperson_lefthand", "ground", "gui", "fixed")) {
            assertTrue(off.getAsJsonObject("display").has(context), context);
        }
        assertEquals("[0,0,12]", off.getAsJsonArray("elements").get(0).getAsJsonObject().get("from").toString());
        assertEquals("cargoverse:block/player_trade_vault_receiver_off", on.get("parent").getAsString());
        assertEquals(off.getAsJsonObject("textures").keySet(), on.getAsJsonObject("textures").keySet());
        for (var entry : off.getAsJsonObject("textures").entrySet()) {
            assertEquals("cargoverse:block/player_trade_vault_receiver_off", entry.getValue().getAsString());
            assertEquals("cargoverse:block/player_trade_vault_receiver_on", on.getAsJsonObject("textures").get(entry.getKey()).getAsString());
        }
        for (String mode : java.util.List.of("off", "on")) {
            try (var stream = getClass().getClassLoader().getResourceAsStream(
                "assets/cargoverse/textures/block/player_trade_vault_receiver_" + mode + ".png")) {
                assertNotNull(stream);
                var image = javax.imageio.ImageIO.read(stream);
                assertEquals(32, image.getWidth());
                assertEquals(32, image.getHeight());
            }
        }
    }

    @Test void coreUsesSharedSettlementItemInsteadOfADuplicateBlockModel() throws Exception {
        var resources = getClass().getClassLoader();
        assertNull(resources.getResource("assets/cargoverse/models/block/player_trade_point/settlement_unit.json"),
            "The installed settlement unit must resolve through the shared item model");
        try (var stream = resources.getResourceAsStream("assets/cargoverse/models/item/void_settlement_unit.json")) {
            assertNotNull(stream);
            var item = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            assertFalse(item.getAsJsonArray("elements").isEmpty());
            for (var texture : item.getAsJsonObject("textures").entrySet()) {
                String id = texture.getValue().getAsString();
                assertNotNull(resources.getResource("assets/cargoverse/textures/" + id.substring("cargoverse:".length()) + ".png"), id);
            }
        }
        for (var element : model("player_trade_point/complete").getAsJsonArray("elements")) {
            var bounds = element.getAsJsonObject();
            assertNotEquals("[20,15,11]", bounds.get("from").toString(),
                "Old settlement-unit geometry must not remain baked into the terminal body");
        }
    }

    private JsonObject model(String id) throws Exception {
        try (var stream = getClass().getClassLoader().getResourceAsStream("assets/cargoverse/models/block/" + id + ".json")) {
            assertNotNull(stream, id);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    @Test void refreshedBodiesKeepTheirInstrumentsAndSeparateRuntimeParts() throws Exception {
        var counts = Map.of("player_container_loader/complete", 23, "player_cargo_unloader/complete", 15,
            "player_trade_point/complete", 22, "player_trade_inventory_terminal/body", 22,
            "player_warehouse_information_cabinet/body", 24, "player_warehouse_information_cabinet/complete", 28,
            "player_trade_beacon/body", 11, "player_trade_beacon/rotor", 9, "player_trade_beacon/complete", 22);
        for (var entry : counts.entrySet()) {
            var model = model(entry.getKey());
            assertEquals(entry.getValue().intValue(), model.getAsJsonArray("elements").size(), entry.getKey());
            assertEquals("minecraft:cutout", model.get("render_type").getAsString());
            for (var texture : model.getAsJsonObject("textures").entrySet()) {
                String id = texture.getValue().getAsString();
                assertTrue(id.startsWith("cargoverse:block/"));
                assertNotNull(getClass().getClassLoader().getResource("assets/cargoverse/textures/" + id.substring("cargoverse:".length()) + ".png"), id);
            }
            if (entry.getKey().endsWith("/body")) for (var element : model.getAsJsonArray("elements")) {
                var object = element.getAsJsonObject();
                assertFalse(object.has("name") && object.get("name").getAsString().startsWith("WorldUi"), "Runtime control baked twice");
            }
        }
    }
    @Test void loweredCargoModelsUseRuntimeOffsetAndNeverExceedVanillaVertexBounds() throws Exception {
        var loader = model("player_container_loader/complete").getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals("[-16,-16,16]", loader.get("from").toString());
        assertEquals("[32,16,32]", loader.get("to").toString());
        var unloader = model("player_cargo_unloader/complete").getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals("[16,-16,0]", unloader.get("from").toString());
        assertEquals("[32,16,32]", unloader.get("to").toString());
        for (String id : java.util.List.of("player_container_loader/complete", "player_cargo_unloader/complete")) {
            double maximumY = -16;
            for (var element : model(id).getAsJsonArray("elements")) {
                for (String key : java.util.List.of("from", "to")) for (var coordinate : element.getAsJsonObject().getAsJsonArray(key))
                    assertTrue(coordinate.getAsDouble() >= -16 && coordinate.getAsDouble() <= 32, id + ": illegal vertex");
                maximumY = Math.max(maximumY, element.getAsJsonObject().getAsJsonArray("to").get(1).getAsDouble());
            }
            assertEquals(31, maximumY, id + ": mast missing or moved");
        }
        for (String id : java.util.List.of("player_container_loader/complete", "player_cargo_unloader/complete", "player_trade_point/complete",
            "player_warehouse_information_cabinet/complete", "player_trade_beacon/complete")) assertTrue(model(id).getAsJsonObject("display").has("gui"));
    }
}
