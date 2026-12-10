package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

class TradePointRegistrationStoreTest {
    @Test
    void registeringTheSameStationAndDefinitionIsIdempotent() {
        var store = new TradePointRegistrationStore();
        var station = registration("test:resource/general/first");
        assertTrue(store.register("point", station).changed());
        var second = store.register("point", station);
        assertFalse(second.changed());
        assertFalse(second.definitionChanged());
        assertEquals(station, store.get("point"));
    }

    @Test
    void changingRegisteredDefinitionReinitializesItsRuntimeState() {
        TradePointEconomySavedData data = new TradePointEconomySavedData();
        TradePointDefinition first = withoutResourceTable(TradePointTestData.definition());
        var secondJson = TradePointTestData.config();
        secondJson.getAsJsonObject("prosperity")
            .addProperty("initial_level", 2);
        TradePointDefinition second = withoutResourceTable(
            TradePointTestData.definition(secondJson));

        data.registerTradePoint("point", registration(
            "test:resource/general/first"));
        assertEquals(0, data.getOrCreate("point", 0L, first).prosperityLevel());

        data.registerTradePoint("point", registration(
            "test:resource/general/second"));
        assertEquals(2, data.getOrCreate("point", 0L, second).prosperityLevel());
    }

    private static TradePointRegistration registration(String definition) {
        return new TradePointRegistration(definition, "minecraft:overworld", new BlockPos(1, 2, 3));
    }

    private static TradePointDefinition withoutResourceTable(
        TradePointDefinition source) {
        return new TradePointDefinition(source.id(), source.manufacturer(),
            source.displayName(), source.nodeRole(), source.ticksPerDay(),
            source.techLevel(), source.prosperityConfig(),
            source.pricing(), null, source.registration(), source.supplyTable());
    }
}
