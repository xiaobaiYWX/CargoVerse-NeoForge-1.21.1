package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.ResourceTables;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointDefinitionTest {
    @Test void readsResourceTableConfiguration() {
        var value = definition();
        assertEquals(id("cargoverse:rex"), value.manufacturer());
        assertEquals(TABLE, value.resourceTable());
        assertEquals(24000, value.ticksPerDay());
        assertEquals(80, value.prosperityRequirementForNextLevel(1));
    }
    @Test void rejectsRemovedProductionFields() {
        for (String field : new String[]{"production_pools", "inventory_profile"}) {
            JsonObject value = config(); value.add(field, new JsonObject());
            assertThrows(IllegalArgumentException.class, () -> definition(value));
        }
        JsonObject value = config();
        value.getAsJsonObject("activity").add("production_multiplier", new JsonObject());
        assertThrows(IllegalArgumentException.class, () -> definition(value));
    }
    @Test void validatesResourceTableReference() {
        assertThrows(IllegalArgumentException.class, () -> definition().validateResourceTable(ResourceTables.EMPTY));
    }
    @Test void rejectsRemovedStationPriceMultipliers() {
        for (String field : new String[]{"buy_price_multiplier", "sell_price_multiplier"}) {
            JsonObject value = config();
            value.getAsJsonObject("pricing").addProperty(field, 1.0D);
            assertThrows(IllegalArgumentException.class, () -> definition(value));
        }
    }

    @Test void readsInlineSpecialOrderPoolAndProsperityRequirement() {
        JsonObject value = config();
        value.getAsJsonObject("modules").add("special_orders", json("""
            {"offer_slots":3,"orders":[
              {"order":"test:first","min_prosperity_level":2,"weight":2},
              {"order":"test:second","min_prosperity_level":0,"weight":1}
            ]}
            """));

        var specialOrders = definition(value).specialOrders();
        assertNotNull(specialOrders);
        assertEquals(3, specialOrders.offerSlots());
        assertEquals(2, specialOrders.orders().size());
        assertFalse(specialOrders.orders().getFirst().availableAt(1));
        assertTrue(specialOrders.orders().getFirst().availableAt(2));
        assertTrue(specialOrders.orders().get(1).availableAt(0));
    }

    @Test void rejectsLegacyOrDuplicateSpecialOrderPools() {
        JsonObject legacy = config();
        legacy.getAsJsonObject("modules").add("special_orders", json("""
            {"min_prosperity_level":0,"definitions_pool":[]}
            """));
        assertThrows(IllegalArgumentException.class, () -> definition(legacy));

        JsonObject duplicate = config();
        duplicate.getAsJsonObject("modules").add("special_orders", json("""
            {"offer_slots":1,"orders":[
              {"order":"test:first","min_prosperity_level":0,"weight":1},
              {"order":"test:first","min_prosperity_level":1,"weight":2}
            ]}
            """));
        assertThrows(IllegalArgumentException.class, () -> definition(duplicate));

        JsonObject moduleLevel = config();
        moduleLevel.getAsJsonObject("modules").add("special_orders", json("""
            {"min_prosperity_level":1,"offer_slots":1,"orders":[
              {"order":"test:first","min_prosperity_level":0,"weight":1}
            ]}
            """));
        assertThrows(IllegalArgumentException.class,
            () -> definition(moduleLevel));
    }
}
