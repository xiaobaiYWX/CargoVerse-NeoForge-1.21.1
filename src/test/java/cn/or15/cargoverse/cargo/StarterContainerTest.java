package cn.or15.cargoverse.cargo;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StarterContainerTest {
    @Test
    void onlyDedicatedStarterDefinitionsMayHaveZeroPointsAndTheirBlueprintsMustBeFree()
            throws Exception {
        var definitions = cn.or15.cargoverse.trade.TradePointTestData.bundled("cargo_containers");
        var id =
                net.minecraft.resources.ResourceLocation.parse("cargoverse:aui/starter_atlas_sd_s");
        var json = definitions.get(id).getAsJsonObject().deepCopy();
        var definition = cn.or15.cargoverse.cargo.data.CargoContainerDefinition.fromJson(id, json);
        assertTrue(definition.isStarter());
        assertEquals(0, definition.dispatchPoints());
        json.add("tags", new com.google.gson.JsonArray());
        assertThrows(
                IllegalArgumentException.class,
                () -> cn.or15.cargoverse.cargo.data.CargoContainerDefinition.fromJson(id, json));
        var data =
                cn.or15.cargoverse.cargo.data.CargoDataSet.fromJson(
                        definitions,
                        cn.or15.cargoverse.trade.TradePointTestData.bundled("manufacturers"));
        var recipe =
                cn.or15.cargoverse.trade.TradePointTestData.bundled("cargo_manufacturing_recipes")
                        .get(id)
                        .getAsJsonObject()
                        .deepCopy();
        recipe.getAsJsonObject("blueprint_cost").addProperty("amount", 1);
        assertThrows(
                IllegalArgumentException.class,
                () -> data.setManufacturingRecipes(java.util.Map.of(id, recipe)));
        assertTrue(
                data.manufacturingRecipeIds().isEmpty(),
                "Invalid reload published a paid starter recipe");
    }

    @Test
    void markerSurvivesUpdatesAndPersistenceWithZeroEffectiveDispatchCost() {
        var source = CargoContainerSavedDataTest.loaded(42L);
        var starter =
                new CargoContainerInstance(
                        source.containerId(),
                        source.ownerId(),
                        source.instanceId(),
                        source.containerDefinitionId(),
                        source.container(),
                        source.load(),
                        source.physical(),
                        source.status(),
                        source.invalidReason(),
                        source.createdGameTime(),
                        source.statusSinceEpochMillis(),
                        source.sourceTerminal(),
                        true);
        var updated =
                starter.withLoad(CargoLoad.EMPTY)
                        .withContainer(source.container())
                        .withPhysical(source.physical())
                        .withStatus("invalid", "destroyed");
        var restored =
                CargoContainerInstanceCodec.decode(
                        CargoContainerInstanceCodec.encode(updated), null);
        assertNotNull(restored);
        assertTrue(restored.starterContainer());
        int points = CargoContainerDispatchPoints.pointsFor(source);
        assertTrue(points > 0);
        assertEquals(
                source.container().dispatchPoints(),
                restored.container().dispatchPoints(),
                "The stored model cost is preserved; the asset entitlement supplies the exemption");
        assertEquals(0, CargoContainerDispatchPoints.pointsFor(restored));
        assertEquals(0, CargoDisplaySnapshot.fromAsset(restored).dispatchPoints());
        var usage = CargoContainerDispatchPoints.usage(java.util.List.of(starter), "S");
        assertEquals(0, usage.occupied());
        assertEquals(
                points,
                CargoContainerDispatchPoints.usage(java.util.List.of(source, starter), "S")
                        .occupied(),
                "An ordinary copy of the same model must still consume points");
    }

    @Test
    void existingOrdinarySavesDoNotBecomeStarterEquipment() {
        var tag = CargoContainerInstanceCodec.encode(CargoContainerSavedDataTest.loaded(7L));
        tag.remove("StarterContainer");
        tag.remove("Load");
        assertFalse(CargoContainerInstanceCodec.decode(tag, null).starterContainer());
    }
}
