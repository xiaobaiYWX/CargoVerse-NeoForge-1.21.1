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
}
