package cn.or15.cargoverse.playertrade;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeLogisticsResourcesTest {
    private JsonObject resource(String path) throws Exception {
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static final String PREFIX = "cargoverse:block/player_trade_logistics_tunnel";
    private static final List<String> DIRECTIONS = List.of("north", "east", "south", "west");
    private boolean matches(JsonObject condition, Map<String, String> state) {
        for (var entry : condition.entrySet()) {
            if (entry.getKey().equals("OR")) {
                boolean any = false;
                for (var alternative : entry.getValue().getAsJsonArray()) any |= matches(alternative.getAsJsonObject(), state);
                if (!any) return false;
            } else if (!entry.getValue().getAsString().equals(state.get(entry.getKey()))) return false;
        }
        return true;
    }
    private String direction(JsonObject model, boolean cap) {
        int rotation = model.has("y") ? model.get("y").getAsInt() : 0;
        return DIRECTIONS.get((rotation / 90 + (cap ? 2 : 0)) % 4);
    }
    @Test void allHorizontalConfigurationsAssembleExactlyOneCoreAndTheirOwnEndPieces() throws Exception {
        var parts = resource("assets/cargoverse/blockstates/player_trade_logistics_tunnel.json").getAsJsonArray("multipart");
        for (int mask = 0; mask < 16; mask++) for (String axis : List.of("x", "z")) for (boolean active : List.of(false, true)) {
            var state = new java.util.HashMap<String, String>();
            int layoutMask = mask;
            state.put("shape", mask == 0 ? "isolated_" + axis : mask == 15 ? "cross"
                : java.util.stream.IntStream.range(0, 4).filter(i -> (layoutMask & (1 << i)) != 0)
                    .mapToObj(DIRECTIONS::get).collect(java.util.stream.Collectors.joining("_")));
            state.put("active", String.valueOf(active));
            var selected = new ArrayList<JsonObject>();
            for (var part : parts) if (matches(part.getAsJsonObject().getAsJsonObject("when"), state))
                selected.add(part.getAsJsonObject().getAsJsonObject("apply"));
            var cores = selected.stream().filter(model -> !model.get("model").getAsString().contains("_connector")
                && !model.get("model").getAsString().endsWith("_cap")).toList();
            assertEquals(1, cores.size(), state.toString());
            int count = Integer.bitCount(mask);
            String type = count <= 1 || mask == 5 || mask == 10 ? "straight" : count == 2 ? "corner" : count == 3 ? "tee" : "cross";
            var core = cores.getFirst();
            assertEquals(PREFIX + "_" + type + (active ? "_on" : ""), core.get("model").getAsString());
            int rotation = core.has("y") ? core.get("y").getAsInt() / 90 : 0;
            var basePorts = switch (type) {
                case "straight" -> List.of(0, 2); case "corner" -> List.of(0, 3);
                case "tee" -> List.of(0, 2, 3); default -> List.of(0, 1, 2, 3);
            };
            var visiblePorts = basePorts.stream().map(index -> DIRECTIONS.get((index + rotation) % 4)).collect(java.util.stream.Collectors.toSet());
            var flanges = new java.util.HashSet<String>(); var caps = new java.util.HashSet<String>();
            for (var model : selected) {
                String name = model.get("model").getAsString();
                if (name.contains("_connector")) assertTrue(flanges.add(direction(model, false)), "Duplicate flange");
                if (name.endsWith("_cap")) assertTrue(caps.add(direction(model, true)), "Duplicate cap");
                assertFalse(model.has("x"), "Vertical rotation was enabled");
            }
            assertEquals(count, flanges.size(), state.toString());
            assertEquals(count == 0 ? 2 : count == 1 ? 1 : 0, caps.size(), state.toString());
            assertTrue(java.util.Collections.disjoint(flanges, caps));
            var filled = new java.util.HashSet<>(flanges); filled.addAll(caps);
            assertEquals(visiblePorts, filled, state.toString());
            for (int i = 0; i < 4; i++) assertEquals((mask & (1 << i)) != 0, flanges.contains(DIRECTIONS.get(i)));
            if (mask == 0) assertEquals(axis.equals("x") ? Set.of("east", "west") : Set.of("north", "south"), caps);
        }
    }
    @Test void rampsStayBareAndEveryEndpointUsesAnOrdinaryCoreFlangesAndTheSameJoint() throws Exception {
        var parts = resource("assets/cargoverse/blockstates/player_trade_logistics_tunnel.json").getAsJsonArray("multipart");
        for (int i = 0; i < 4; i++) for (boolean active : List.of(false, true)) {
            for (String kind : List.of("rising", "lower", "upper")) for (int planarMask = 0; planarMask < 16; planarMask++) {
                int grade = kind.equals("lower") ? i : (i + 2) % 4;
                if (kind.equals("rising") ? planarMask != 0 : (planarMask & (1 << grade)) != 0) continue;
                var state = Map.of("shape", kind + "_" + DIRECTIONS.get(i) + (kind.equals("rising") ? "" : "_" + planarMask),
                    "active", String.valueOf(active));
                var selected = new ArrayList<JsonObject>();
                for (var part : parts) if (matches(part.getAsJsonObject().getAsJsonObject("when"), state))
                    selected.add(part.getAsJsonObject().getAsJsonObject("apply"));
                if (kind.equals("rising")) {
                    assertEquals(1, selected.size());
                    assertEquals(PREFIX + "_ramp" + (active ? "_on" : ""), selected.getFirst().get("model").getAsString());
                    assertEquals(DIRECTIONS.get(i), DIRECTIONS.get(((selected.getFirst().has("y") ? selected.getFirst().get("y").getAsInt() : 0) / 90 + 2) % 4));
                    continue;
                }
                int renderMask = planarMask | (1 << grade);
                int count = Integer.bitCount(renderMask);
                String type = count == 1 || renderMask == 5 || renderMask == 10 ? "straight" : count == 2 ? "corner" : count == 3 ? "tee" : "cross";
                var cores = selected.stream().filter(model -> model.get("model").getAsString().equals(PREFIX + "_" + type + (active ? "_on" : ""))).toList();
                assertEquals(1, cores.size(), state.toString());
                int rotation = cores.getFirst().has("y") ? cores.getFirst().get("y").getAsInt() / 90 : 0;
                var basePorts = switch (type) {
                    case "straight" -> List.of(0, 2); case "corner" -> List.of(0, 3);
                    case "tee" -> List.of(0, 2, 3); default -> List.of(0, 1, 2, 3);
                };
                var visiblePorts = basePorts.stream().map(index -> DIRECTIONS.get((index + rotation) % 4)).collect(java.util.stream.Collectors.toSet());
                var joint = selected.stream().filter(model -> model.get("model").getAsString().equals(PREFIX + "_joint")).toList();
                assertEquals(1, joint.size(), state.toString());
                assertEquals(DIRECTIONS.get(grade), direction(joint.getFirst(), false), state.toString());
                var flanges = new java.util.HashSet<String>(); var caps = new java.util.HashSet<String>();
                for (var model : selected) {
                    String name = model.get("model").getAsString();
                    assertFalse(model.has("x"), "Joint must not be flipped vertically");
                    if (name.contains("_connector")) assertTrue(flanges.add(direction(model, false)), "Duplicate flange");
                    if (name.endsWith("_cap")) assertTrue(caps.add(direction(model, true)), "Duplicate cap");
                }
                assertEquals(count, flanges.size(), state.toString());
                assertEquals(count == 1 ? 1 : 0, caps.size(), state.toString());
                assertEquals(2 + count + caps.size(), selected.size(), state.toString());
                for (int port = 0; port < 4; port++) assertEquals((renderMask & (1 << port)) != 0, flanges.contains(DIRECTIONS.get(port)));
                assertTrue(java.util.Collections.disjoint(flanges, caps));
                var filled = new java.util.HashSet<>(flanges); filled.addAll(caps);
                assertEquals(visiblePorts, filled, state.toString());
            }
        }
    }
    @Test void exportedModelsAndActiveVariantsResolveOnlyProjectTextures() throws Exception {
        for (var part : List.of("straight", "corner", "tee", "cross", "connector", "cap", "ramp", "joint")) {
            var model = resource("assets/cargoverse/models/block/player_trade_logistics_tunnel_" + part + ".json");
            assertFalse(model.getAsJsonArray("elements").isEmpty());
            assertEquals("minecraft:cutout", model.get("render_type").getAsString());
            checkTextures(model);
            if (!part.equals("cap") && !part.startsWith("joint")) {
                var on = resource("assets/cargoverse/models/block/player_trade_logistics_tunnel_" + part + "_on.json");
                assertEquals(PREFIX + "_" + part, on.get("parent").getAsString());
                checkTextures(on);
                assertTrue(on.getAsJsonObject("textures").entrySet().stream().allMatch(entry -> entry.getValue().getAsString().endsWith("_on")));
            }
        }
        var item = resource("assets/cargoverse/models/item/player_trade_logistics_tunnel.json");
        assertEquals(8, item.getAsJsonArray("elements").size());
        assertTrue(item.getAsJsonObject("display").has("gui")); checkTextures(item);
    }
    private void checkTextures(JsonObject model) {
        for (var entry : model.getAsJsonObject("textures").entrySet()) {
            var texture = entry.getValue().getAsString();
            assertTrue(texture.startsWith("cargoverse:block/logistics_tunnel/"), texture);
            assertNotNull(getClass().getClassLoader().getResource("assets/cargoverse/textures/" + texture.substring("cargoverse:".length()) + ".png"), texture);
        }
    }
    @Test void temporaryRecipeAndLootUseNewTunnelIdentity() throws Exception {
        var recipe = resource("data/cargoverse/recipe/player_trade_logistics_tunnel.json");
        assertEquals("cargoverse:player_trade_logistics_tunnel", recipe.getAsJsonObject("result").get("id").getAsString());
        assertEquals("create:fluid_pipe", recipe.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("item").getAsString());
        var loot = resource("data/cargoverse/loot_table/blocks/player_trade_logistics_tunnel.json");
        assertEquals("cargoverse:player_trade_logistics_tunnel", loot.getAsJsonArray("pools").get(0).getAsJsonObject()
            .getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
    }
}
