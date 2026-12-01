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
        var originalManufacturing = binding(1, "test:manufacturing/original");
        assertTrue(store.register("point", registration("point_definition", Map.of(
            "cargo_manufacturing_platform", originalManufacturing))).changed());

        var changedCandidate = binding(2, "test:manufacturing/reloaded");
        var registrationModule = binding(3, "test:registration/default");
        assertTrue(store.register("point", registration("point_definition", Map.of(
            "cargo_manufacturing_platform", changedCandidate,
            "registration_point", registrationModule))).changed());

        assertEquals(originalManufacturing.definition(), store.get("point").modules().get("cargo_manufacturing_platform").definition());
        assertEquals(2, store.get("point").modules().get("cargo_manufacturing_platform").minProsperityLevel());
        assertEquals(registrationModule, store.get("point").modules().get("registration_point"));
    }

    @Test
    void sameDefinitionRemovesModulesNoLongerDeclaredByTheDataPack() {
        TradePointRegistrationStore store = new TradePointRegistrationStore();
        store.register("point", registration("point_definition", Map.of(
            "registration_point", binding(0, "test:registration/default"),
            "cargo_manufacturing_platform", binding(0, "test:manufacturing/default"))));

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
        store.register("point", registration("first", Map.of("cargo_manufacturing_platform", binding(1, "test:manufacturing/first"))));
        var replacement = binding(0, "test:manufacturing/second");
        var change = store.register("point", registration("second", Map.of("cargo_manufacturing_platform", replacement)));

        assertTrue(change.definitionChanged());
        assertEquals(replacement, store.get("point").modules().get("cargo_manufacturing_platform"));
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
            "test:resource/general/first", Map.of()));
        assertEquals(0, data.getOrCreate("point", 0L, first).prosperityLevel());

        data.registerTradePoint("point", registration(
            "test:resource/general/second", Map.of()));
        assertEquals(2, data.getOrCreate("point", 0L, second).prosperityLevel());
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
            source.techLevel(), source.prosperityConfig(),
            source.pricing(), null, source.modules());
    }
}
