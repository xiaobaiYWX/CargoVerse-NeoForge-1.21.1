package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemTransportRulesTest {
    private static ResourceLocation id(String path) { return ResourceLocation.parse(path); }
    private static final ResourceLocation IRON = id("minecraft:iron_ingot");
    private static final ResourceLocation COPPER = id("minecraft:copper_ingot");
    private static final ResourceLocation CUSTOM = id("addon:custom_part");
    private static final Set<ResourceLocation> ITEMS = Set.of(IRON, COPPER, CUSTOM);

    private static ItemTransportProfile fallback() {
        return new ItemTransportProfile(id("test:default"), CargoClass.GENERAL_SUPPLIES, 1, null, List.of());
    }
    private static ItemTransportProfile metal(String name, String tag, double mass) {
        return new ItemTransportProfile(id(name), CargoClass.PROCESSED_RESOURCE, mass, id(tag), List.of());
    }

    @Test void tagMembershipAndFallbackDoNotRewriteItemIdentity() {
        var metals = metal("test:metal", "test:metals", 2);
        var rules = ItemTransportRules.compile(List.of(fallback(), metals), ITEMS,
            tag -> Set.of(IRON, COPPER));
        assertEquals(metals.snapshot(), rules.resolve(IRON));
        assertEquals(metals.snapshot(), rules.resolve(COPPER));
        assertEquals(fallback().snapshot(), rules.resolve(CUSTOM));
        assertEquals(2, rules.classifiedItemCount());
        assertEquals(200, rules.resolve(IRON).massFor(100));
    }

    @Test void reportsAllConflictingProfilesAndTagSources() {
        var error = assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(
            List.of(fallback(), metal("test:a", "test:tag_a", 1), metal("test:b", "test:tag_b", 2)),
            ITEMS, tag -> Set.of(IRON)));
        for (String source : new String[]{"minecraft:iron_ingot", "test:a", "test:b", "test:tag_a", "test:tag_b"}) {
            assertTrue(error.getMessage().contains(source), source);
        }
    }

    @Test void classificationSnapshotCoversUntradedItemsWithoutSendingTransportParameters() {
        var sameClass = new ItemTransportProfile(id("test:same_class"), CargoClass.GENERAL_SUPPLIES,
            100, id("test:custom"), List.of());
        var rules = ItemTransportRules.compile(List.of(fallback(), metal("test:metals", "test:metals", 2), sameClass),
            ITEMS, tag -> tag.equals(id("test:custom")) ? Set.of(CUSTOM) : Set.of(IRON, COPPER));
        var snapshot = rules.classifications();
        assertEquals(CargoClass.GENERAL_SUPPLIES, snapshot.defaultClass());
        assertEquals(Map.of(IRON, CargoClass.PROCESSED_RESOURCE, COPPER, CargoClass.PROCESSED_RESOURCE),
            snapshot.overrides());
        for (var item : ITEMS) assertEquals(rules.resolve(item).cargoClass(), snapshot.resolve(item));
        assertEquals(CargoClass.GENERAL_SUPPLIES, snapshot.resolve(id("addon:unlisted_item")));
    }

    @Test void rejectsMissingDefaultsDuplicateIdsAndMissingTags() {
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(List.of(), ITEMS, tag -> Set.of()));
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(
            List.of(metal("test:a", "test:tag", 1)), ITEMS, tag -> Set.of()));
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(
            List.of(fallback(), fallback()), ITEMS, tag -> Set.of()));
        var otherDefault = new ItemTransportProfile(id("test:other_default"), CargoClass.NONE, 0, null, List.of());
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(
            List.of(fallback(), otherDefault), ITEMS, tag -> Set.of()));
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(
            List.of(fallback(), metal("test:a", "test:tag", 1)), ITEMS, tag -> null));
    }

    @Test void rejectsUnknownAndAirMembersButAllowsAnExplicitEmptyTag() {
        var profiles = List.of(fallback(), metal("test:a", "test:tag", 1));
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(profiles, ITEMS,
            tag -> Set.of(id("missing:item"))));
        assertThrows(IllegalArgumentException.class, () -> ItemTransportRules.compile(profiles,
            Set.of(id("minecraft:air")), tag -> Set.of(id("minecraft:air"))));
        assertEquals(0, ItemTransportRules.compile(profiles, ITEMS, tag -> Set.of()).classifiedItemCount());
    }

    @Test void failedReloadPreservesPublishedGenerationAndLoadedSnapshot() {
        var book = new ItemTransportRuleBook();
        assertThrows(IllegalStateException.class, book::snapshot);
        var first = book.publish(List.of(fallback(), metal("test:a", "test:tag", 2)), ITEMS, tag -> Set.of(IRON));
        var loaded = first.rules().resolve(IRON);
        assertThrows(IllegalArgumentException.class, () -> book.publish(
            List.of(fallback(), metal("test:a", "test:tag", 5), metal("test:b", "test:other", 6)),
            ITEMS, tag -> Set.of(IRON)));
        assertSame(first, book.snapshot());
        var next = book.publish(List.of(fallback(), metal("test:a", "test:tag", 5)), ITEMS, tag -> Set.of(IRON));
        assertEquals(2, next.revision());
        assertEquals(2, loaded.unitMass());
        assertEquals(5, next.rules().resolve(IRON).unitMass());
        assertNotEquals(loaded, next.rules().resolve(IRON));
    }

    @Test void profilesContainNoMarketOrCapacityWeightsAndRejectUnknownClasses() {
        var json = profileJson();
        var profile = ItemTransportProfile.fromJson(id("test:profile"), json);
        assertEquals(CargoClass.GENERAL_SUPPLIES, profile.cargoClass());
        assertTrue(profile.isDefault());
        for (String removed : new String[]{"base_integrity", "base_value", "price", "capacity_cost"}) {
            var invalid = json.deepCopy(); invalid.addProperty(removed, 1);
            assertThrows(IllegalArgumentException.class, () -> ItemTransportProfile.fromJson(id("test:p"), invalid));
        }
        json.addProperty("cargo_class", "typo");
        assertThrows(IllegalArgumentException.class, () -> ItemTransportProfile.fromJson(id("test:p"), json));
    }

    @Test void newLossParametersRequireIntegerCountsAndIntervals() {
        var json = profileJson();
        json.add("transport_requirements", JsonParser.parseString("""
            [{"id":"cargoverse:time_limit","protection_ticks":100,"loss_interval_ticks":20,"loss_count":10}]
            """));
        var snapshot = ItemTransportProfile.fromJson(id("test:p"), json).snapshot();
        var changed = snapshot.requirements(); changed.get(0).getAsJsonObject().addProperty("loss_count", 999);
        assertEquals(10, snapshot.requirements().get(0).getAsJsonObject().get("loss_count").getAsInt());
        assertEquals(snapshot, ItemTransportProfile.fromJson(id("test:p"), json.deepCopy()).snapshot());
        for (String value : new String[]{"0", "-1", "1.5", "\"10\""}) {
            var invalid = json.deepCopy();
            invalid.getAsJsonArray("transport_requirements").get(0).getAsJsonObject()
                .add("loss_count", JsonParser.parseString(value));
            assertThrows(IllegalArgumentException.class, () -> ItemTransportProfile.fromJson(id("test:p"), invalid));
        }
        var legacy = json.deepCopy();
        legacy.getAsJsonArray("transport_requirements").get(0).getAsJsonObject().addProperty("damage_per_second", 0.5);
        assertThrows(IllegalArgumentException.class, () -> ItemTransportProfile.fromJson(id("test:p"), legacy));
    }

    @Test void profileConfigurationRejectsRemovedAndEmptyClasses() {
        for (String removed : List.of("none", "refined_resource", "aquatic", "special_resource")) {
            var json = profileJson();
            json.addProperty("cargo_class", removed);
            assertThrows(IllegalArgumentException.class, () -> ItemTransportProfile.fromJson(id("test:p"), json));
        }
    }

    private static JsonObject profileJson() {
        return JsonParser.parseString("""
            {"schema_version":1,"cargo_class":"general_supplies","unit_mass":1,"transport_requirements":[]}
            """).getAsJsonObject();
    }
}
