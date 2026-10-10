package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TradePointRegistrationStoreTest {
    @Test
    void sameDefinitionPreservesExistingSelectionsAndOnlyAddsNewModules() {
        TradePointRegistrationStore store = new TradePointRegistrationStore();
        var originalShop = binding(1, "test:shop/original");
        assertTrue(store.register("point", registration("point_definition", Map.of(
            "item_shop", originalShop))).changed());

        var changedCandidate = binding(2, "test:shop/reloaded");
        var manufacturing = binding(3, "test:manufacturing/default");
        assertTrue(store.register("point", registration("point_definition", Map.of(
            "item_shop", changedCandidate,
            "cargo_manufacturing_platform", manufacturing))).changed());

        assertEquals(originalShop.definition(), store.get("point").modules().get("item_shop").definition());
        assertEquals(2, store.get("point").modules().get("item_shop").minProsperityLevel());
        assertEquals(manufacturing, store.get("point").modules().get("cargo_manufacturing_platform"));
    }

    @Test
    void sameDefinitionRemovesModulesNoLongerDeclaredByTheDataPack() {
        TradePointRegistrationStore store = new TradePointRegistrationStore();
        store.register("point", registration("point_definition", Map.of(
            "registration_point", binding(0, "test:registration/default"),
            "item_shop", binding(0, "test:shop/default"))));

        assertTrue(store.register("point", registration("point_definition",
            Map.of("registration_point", binding(0,
                "test:registration/reloaded")))).changed());

        assertEquals(Set.of("registration_point"),
            store.get("point").modules().keySet());
        assertEquals(ResourceLocation.parse("test:registration/default"),
            store.get("point").modules().get("registration_point").definition());
    }

    @Test
    void changingTradePointDefinitionReplacesModuleSelections() {
        TradePointRegistrationStore store = new TradePointRegistrationStore();
        store.register("point", registration("first", Map.of("item_shop", binding(1, "test:shop/first"))));
        var replacement = binding(0, "test:shop/second");
        var change = store.register("point", registration("second", Map.of("item_shop", replacement)));

        assertTrue(change.definitionChanged());
        assertEquals(replacement, store.get("point").modules().get("item_shop"));
    }

    @Test
    void changingRegisteredDefinitionReinitializesItsRuntimeState() {
        TradePointEconomySavedData data = new TradePointEconomySavedData();
        TradePointDefinition first = withoutResourceTable(TradePointTestData.definition());
        var secondJson = TradePointTestData.config();
        secondJson.getAsJsonObject("activity")
            .addProperty("initial_activity", 0.75D);
        TradePointDefinition second = withoutResourceTable(
            TradePointTestData.definition(secondJson));

        data.registerTradePoint("point", registration(
            "test:resource/general/first", Map.of()));
        assertEquals(0.0D, data.getOrCreate("point", 0L, first).activity());

        data.registerTradePoint("point", registration(
            "test:resource/general/second", Map.of()));
        assertEquals(0.75D, data.getOrCreate("point", 0L, second).activity());
    }

    private static TradePointRegistration registration(String definition,
        Map<String, TradePointModuleBinding> modules) {
        return new TradePointRegistration(definition, "minecraft:overworld", new BlockPos(1, 2, 3), modules);
    }

    private static TradePointModuleBinding binding(int level, String definition) {
        return new TradePointModuleBinding(level, ResourceLocation.parse(definition));
    }

    private static TradePointDefinition withoutResourceTable(
        TradePointDefinition source) {
        return new TradePointDefinition(source.id(), source.manufacturer(),
            source.displayName(), source.nodeRole(), source.ticksPerDay(),
            source.techLevel(), source.prosperityConfig(), source.activityConfig(),
            source.pricing(), null, source.modules(), source.specialOrders());
    }
}
