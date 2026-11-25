package cn.or15.cargoverse.cargo.transport.model;

import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.StrictDataJson;
import cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition;
import cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportConfigurationTest {
    private static final String LOSS="\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}";
    private static JsonObject json(String value) { return JsonParser.parseString(value).getAsJsonObject(); }
    private static TransportTypes.Conditions conditions(String value) { return TransportConfiguration.conditions(json(value),"test:cargo.transport_conditions"); }
    private static TransportTypes.Abilities abilities(String value) { return TransportConfiguration.abilities(json(value),"test:container.abilities"); }
    private static String condition(String id,String parameters) { return "{\"cargoverse:"+id+"\":{"+parameters+"}}"; }
    private static TransportConfiguration.CompiledAbilities customAbilities() {
        return abilities("""
            {"cargoverse:containment":{"level":1},"cargoverse:sealing":{"level":1},
             "cargoverse:cushioning":{"velocity_change_bonus":0.37},
             "cargoverse:vacuum_insulation":{"level":2},
             "cargoverse:thermal_control":{"level":3},
             "cargoverse:light_blocking":{"reduction":7}}
            """).compile();
    }
    @Test void removedPressureStrengthIsRejectedInsteadOfSilentlyReinstated() {
        assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:pressure_resistance\":{\"max_difference\":1}}"));
        assertThrows(IllegalArgumentException.class,()->TransportJson.capabilities(json("{\"pressure_resistance_level\":1}"),"retired"));
    }
    @Test void materialConditionsHaveFixedProtectionThresholdsAndShareTheEvaluator() {
        for(String name:List.of("powder","volatile")) {
            var declaration=conditions(condition(name,LOSS));
            var p=declaration.compile();
            int required=1;
            assertEquals(required,name.equals("volatile")?p.sealing().requiredLevel():p.containment().requiredLevel());
            assertEquals(declaration,conditions(TransportConfiguration.write(declaration).toString()));
            assertThrows(IllegalArgumentException.class,()->conditions(condition(name,"\"required_level\":1,"+LOSS)));
            for(int level=0;level<=2;level++) {
                var capabilities=name.equals("volatile")?new TransportCapabilities(0,level,0,0,0,0):new TransportCapabilities(level,0,0,0,0,0);
                var rules=snapshot(p,capabilities);
                var state=TransportEvaluator.initialize(rules,observation(0,40.0,1.0,false,0,true));
                assertEquals(level>=required?0:1,TransportEvaluator.observe(rules,OFF,state,observation(20,40.0,1.0,false,0,true),100).lostAmount(),name+" / "+level);
            }
        }
        assertThrows(IllegalArgumentException.class,()->conditions("{\"cargoverse:fragments\":{"+LOSS+"},\"cargoverse:powder\":{"+LOSS+"}}"));
        for(String obsolete:List.of("containment_required","sealing_required"))
            assertThrows(IllegalArgumentException.class,()->conditions(condition(obsolete,LOSS)));
    }
    @Test void abilityGradesRoundTripWithoutReplacingPhysicalResponseAndSingleGradeLightsRejectExtraGrades() {
        for(int level=1;level<=3;level++) {
            var declaration=abilities("{\"cargoverse:cushioning\":{\"level\":"+level+",\"velocity_change_bonus\":3.7}}");
            var entry=declaration.entries().getFirst();
            assertEquals(level,entry.level());
            assertEquals(declaration,abilities(TransportConfiguration.write(declaration).toString()));
            assertEquals(3.7,TransportAbilityResponse.velocityToleranceBonus(declaration.compile().capabilities(),TransportCalibration.DEFAULT));
            var token=TransportLabels.ability(entry);
            assertNotNull(TransportLabels.description(token));
            assertEquals(entry.type().artwork(),TransportLabels.artwork(token));
        }
        for(String value:List.of("{\"cargoverse:light_blocking\":{\"level\":2,\"reduction\":7}}",
            "{\"cargoverse:internal_lighting\":{\"level\":2,\"max_light\":15}}",
            "{\"cargoverse:cushioning\":{\"level\":4,\"velocity_change_bonus\":1}}"))
            assertThrows(IllegalArgumentException.class,()->abilities(value));
    }
    @Test void codeOwnsAllDocumentedTypesAndMetadata() {
        assertEquals(12,TransportTypes.CONDITIONS.size()); assertEquals(10,TransportTypes.ABILITIES.size());
        for(var type:java.util.stream.Stream.concat(TransportTypes.CONDITIONS.stream(),TransportTypes.ABILITIES.stream()).toList()) {
            assertSame(type,TransportTypes.require(type.side(),type.id()));
            assertFalse(type.slots().isEmpty()); assertFalse(type.icon().getPath().isEmpty());
            assertTrue(type.descriptionKey().startsWith(type.nameKey()));
        }
    }
    @Test void parserRejectsUnknownTypesParametersAndExecutableStateScripts() {
        for(String value:List.of("{\"other:fragile\":{}}",condition("fragile","\"max_velocity_change\":3,\"damage_amount\":1,\"state\":\"temperature\""),
            condition("powder","\"level\":2,"+LOSS),condition("perishable","\"profile\":\"other:test\"")))
            assertTrue(assertThrows(IllegalArgumentException.class,()->conditions(value)).getMessage().contains("test:cargo"));
        assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:cushioning\":{\"level\":2}}"));
        assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:sealing\":{\"level\":2,\"exchange_time_seconds\":10}}"));
    }
    @Test void incompleteAndCoercedParametersFailRatherThanUseHiddenStrength() {
        for(String value:List.of("{}","{\"max_velocity_change\":3}","{\"max_velocity_change\":\"3\",\"damage_amount\":1}",
            "{\"max_velocity_change\":3,\"damage_amount\":1.5}","{\"max_velocity_change\":0,\"damage_amount\":1}"))
            assertThrows(IllegalArgumentException.class,()->conditions("{\"cargoverse:fragile\":"+value+"}"));
        for(String value:List.of("{}","{\"velocity_change_bonus\":null}","{\"velocity_change_bonus\":\"1\"}","{\"velocity_change_bonus\":-0.1}"))
            assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:cushioning\":"+value+"}"));
    }
    @Test void simultaneousThermalExposureUsesBothIndependentSchedulesAfterReload() {
        var p=conditions("""
            {"cargoverse:frozen_transport":{"loss":{"grace_ticks":20,"interval_ticks":20,"amount":2}},
             "cargoverse:warm_transport":{"loss":{"grace_ticks":40,"interval_ticks":20,"amount":3}}}
            """).compile();
        assertEquals(p,TransportJson.properties(TransportJson.writeProperties(p),"saved"));
        assertEquals(Set.of("cargoverse:transport/property/frozen_transport","cargoverse:transport/property/warm_transport"),
            Set.copyOf(TransportLabels.properties(p)));
        var rules=snapshot(p);
        var initial=TransportEvaluator.initialize(rules,at(0));
        var waiting=TransportEvaluator.observe(rules,OFF,initial,at(20),100);
        assertEquals(0,waiting.lostAmount());
        var first=TransportEvaluator.observe(rules,OFF,waiting.state(),at(40),100);
        assertEquals(Map.of(TransportState.Factor.FROZEN_EXPOSURE,2),first.losses());
        var restored=TransportJson.state(TransportJson.writeState(first.state()),rules,"saved");
        assertEquals(first.state().paused(),restored);
        var baseline=TransportEvaluator.observe(rules,OFF,restored,at(1000),98);
        assertEquals(0,baseline.lostAmount());
        var both=TransportEvaluator.observe(rules,OFF,baseline.state(),at(1020),98);
        assertEquals(Map.of(TransportState.Factor.FROZEN_EXPOSURE,2,TransportState.Factor.WARM_EXPOSURE,3),both.losses());
    }
    @Test void previousSharedClockPreservesItsProgressWhenMigratedToSeparateCounters() {
        var p=conditions("""
            {"cargoverse:frozen_transport":{"loss":{"grace_ticks":20,"interval_ticks":20,"amount":2}},
             "cargoverse:warm_transport":{"loss":{"grace_ticks":20,"interval_ticks":20,"amount":2}}}
            """).compile();
        var old=json("""
            {"format_version":4,"effective_age_ticks":30,"impact_sequence":0,"impact_settled":false,
             "exposure_ticks":{"aging":{"grace_remaining":0,"remainder_ticks":10}}}
            """);
        var state=TransportJson.state(old,snapshot(p),"legacy");
        assertEquals(0,state.effectiveAgeTicks());
        assertEquals(state.violationTimers().get(TransportState.Factor.FROZEN_EXPOSURE),state.violationTimers().get(TransportState.Factor.WARM_EXPOSURE));
        assertEquals(10,state.violationTimers().get(TransportState.Factor.WARM_EXPOSURE).remainderTicks());
    }
    @Test void legacyThermalBudgetsRestoreIndependentExposureProgress() {
        var legacyConditions = json("""
            {"cargoverse:frozen_transport":{"budget_ticks":20,"loss":{"interval_ticks":20,"amount":2}},
             "cargoverse:warm_transport":{"budget_ticks":40,"loss":{"interval_ticks":20,"amount":3}}}
            """);
        assertThrows(IllegalArgumentException.class, () -> TransportConfiguration.conditions(legacyConditions, "authored"));
        var properties = TransportConfiguration.frozenConditions(legacyConditions, "saved").compile();
        var state = TransportJson.state(json("""
            {"format_version":5,"effective_age_ticks":25,"impact_sequence":0,"impact_settled":false,
             "exposure_ticks":{"aging":{"grace_remaining":0,"remainder_ticks":5},
                               "warm_aging":{"grace_remaining":15,"remainder_ticks":0}}}
            """), snapshot(properties), "saved");
        assertEquals(20, properties.frozenExposure().graceTicks());
        assertEquals(40, properties.warmExposure().graceTicks());
        assertEquals(new TransportState.ViolationTimer(0, 5), state.violationTimers().get(TransportState.Factor.FROZEN_EXPOSURE));
        assertEquals(new TransportState.ViolationTimer(15, 0), state.violationTimers().get(TransportState.Factor.WARM_EXPOSURE));
    }
    @Test void conflictingClimateAndLightBoundsAccrueAllFourLosses() {
        var properties=conditions("""
            {"cargoverse:cold_sensitive":{"min_temperature":45,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":2}},
             "cargoverse:heat_sensitive":{"max_temperature":30,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":3}},
             "cargoverse:light_sensitive":{"max_light":4,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":5}},
             "cargoverse:requires_light":{"min_light":10,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":7}}}
            """).compile();
        var rules=snapshot(properties);
        var start=observation(0,40.0,1.0,false,7,false);
        var end=observation(20,40.0,1.0,false,7,false);
        var result=TransportEvaluator.observe(rules,OFF,TransportEvaluator.initialize(rules,start),end,100);
        assertEquals(Map.of(TransportState.Factor.TEMPERATURE_LOWER,2,TransportState.Factor.TEMPERATURE_UPPER,3,
            TransportState.Factor.LIGHT,5,TransportState.Factor.LIGHT_LOWER,7),result.losses());
        assertEquals(result.losses().keySet(),Set.copyOf(TransportPresentation.factors(properties)));
        assertEquals(17,result.lostAmount());
        var depleted=TransportEvaluator.observe(rules,OFF,TransportEvaluator.initialize(rules,start),end,6);
        assertEquals(6,depleted.lostAmount());
        assertEquals(6,depleted.losses().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(result.state().paused(),TransportJson.state(TransportJson.writeState(result.state()),rules,"saved"));
    }
    @Test void coldAndHeatBoundsComposeSeparatelyFromThermalProtection() {
        var c=conditions("{\"cargoverse:cold_sensitive\":{\"min_temperature\":0,"+LOSS
            +"},\"cargoverse:heat_sensitive\":{\"max_temperature\":20,"+LOSS
            +"},\"cargoverse:frozen_transport\":{\"loss\":{\"grace_ticks\":20,\"interval_ticks\":20,\"amount\":1}}}");
        var p=c.compile();
        assertEquals(0,p.coldLimit().value());
        assertEquals(20,p.heatLimit().value());
        assertTrue(TransportPresentation.compactTraitKeys(p).contains("transport.cargoverse.property.frozen_transport"));
        assertEquals(p,TransportJson.properties(TransportJson.writeProperties(p),"frozen"));
        assertEquals(c,conditions(TransportConfiguration.write(c).toString()));
    }
    @Test void preferredTargetsMustAgreeAndStayInsideCombinedSafetyRange() {
        for(String tail:List.of("\"max_temperature\":20,\"preferred_target\":21", "\"max_temperature\":20,\"preferred_target\":10")) {
            String source="{\"cargoverse:cold_sensitive\":{\"min_temperature\":0,\"preferred_target\":5,"+LOSS+"},\"cargoverse:heat_sensitive\":{"+tail+","+LOSS+"}}";
            assertThrows(IllegalArgumentException.class,()->conditions(source));
        }
        assertThrows(IllegalArgumentException.class,()->conditions(condition("pressure_sensitive","\"min_pressure\":0.5,\"preferred_target\":0.4,"+LOSS)));
        assertThrows(IllegalArgumentException.class,()->conditions(condition("keep_dry","\"max_humidity\":50,\"preferred_target\":-1,"+LOSS)));
    }
    @Test void independentTemperatureBoundariesKeepIndependentExposureAndLossSchedules() {
        var p=conditions("{\"cargoverse:cold_sensitive\":{\"min_temperature\":10,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":2}},"
            +"\"cargoverse:heat_sensitive\":{\"max_temperature\":30,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":3}}}").compile();
        var rules=new TransportSnapshot(1,p,TransportCapabilities.NONE,null,TransportCalibration.DEFAULT);
        var cold=observation(0,0.0,1.0,false,0,false);
        var initial=TransportEvaluator.initialize(rules,cold);
        var result=TransportEvaluator.observe(rules,OFF,initial,observation(20,0.0,1.0,false,0,false),100);
        assertEquals(2,result.lostAmount());
        assertTrue(result.state().violationTimers().containsKey(TransportState.Factor.TEMPERATURE_LOWER));
        assertFalse(result.state().violationTimers().containsKey(TransportState.Factor.TEMPERATURE_UPPER));
        assertEquals(Map.of(TransportState.Factor.TEMPERATURE_LOWER,2),result.losses());
        assertEquals(TransportEvaluator.Risk.LOSS,result.risks().get(TransportState.Factor.TEMPERATURE_LOWER));
        assertEquals(TransportEvaluator.Risk.SAFE,result.risks().get(TransportState.Factor.TEMPERATURE_UPPER));
        assertFalse(TransportJson.restoreState(TransportJson.writeState(result.state()),rules,"saved").quarantined());
        var hot=observation(0,40.0,1.0,false,0,false);
        var heating=TransportEvaluator.observe(rules,OFF,TransportEvaluator.initialize(rules,hot),at(20),100);
        assertEquals(Map.of(TransportState.Factor.TEMPERATURE_UPPER,3),heating.losses());
        assertTrue(heating.state().violationTimers().containsKey(TransportState.Factor.TEMPERATURE_UPPER));
    }
    @Test void mechanicalProcessesCompileAndKeepTheirTypedDeclarations() {
        for(String source:List.of(condition("fragile","\"max_velocity_change\":3,\"damage_amount\":1"),
            condition("keep_upright","\"max_tilt_degrees\":15,"+LOSS))) {
            var c=conditions(source); assertEquals(c,conditions(TransportConfiguration.write(c).toString()));
            assertEquals(c,c.compile().declarations());
        }
        for(String source:List.of("{\"cargoverse:orientation_control\":{}}")) {
            var a=abilities(source); assertEquals(a,abilities(TransportConfiguration.write(a).toString()));
            assertEquals(a,a.compile().capabilities().declarations());
        }
    }
    @Test void automaticIsNotAnAuthoredDirectionAndDirectionSetsAreTypeSpecific() {
        for(String modes:List.of("[\"automatic\"]","[\"pressurizing\"]","[\"cooling\",\"cooling\"]","[]"))
            assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:thermal_control\":{\"supported_modes\":"+modes+",\"target_min\":0,\"target_max\":80,\"rate_per_second\":0.3}}"));
        assertThrows(IllegalArgumentException.class,()->abilities("{\"cargoverse:orientation_control\":{\"enabled\":true}}"));
    }
    @Test void directNumbersAreNeverQuantizedBackIntoLegacyGrades() {
        var parsed=customAbilities(); var c=parsed.capabilities(); var k=TransportCalibration.DEFAULT;
        assertEquals(0,c.cushioningLevel());
        assertEquals(0.37,TransportAbilityResponse.velocityToleranceBonus(c,k));
        assertEquals(8,TransportAbilityResponse.internalLight(c,k,15));
        c.requireLiquidChamber();
    }
    @Test void ordinaryShellBaselineExistsWithoutClaimingAnUnconfiguredAbility() {
        var c=abilities("{}").compile().capabilities();
        assertEquals(0,TransportAbilityResponse.velocityToleranceBonus(c,TransportCalibration.DEFAULT));
        assertTrue(TransportLabels.capabilities(c,true).isEmpty());
    }
    @Test void zeroDirectRequirementsDoNotCreateSimulationWorkOrDisplayLabels() {
        var p=conditions("{}").compile();
        assertThrows(IllegalArgumentException.class,()->conditions(condition("powder","\"required_level\":0")));
        assertEquals(TransportProperties.NONE,p);
        assertTrue(TransportLabels.properties(p).isEmpty());
        assertEquals(TransportProperties.NONE,conditions(condition("light_sensitive","\"max_light\":15,"+LOSS)).compile());
    }
    @Test void freezesCanonicalDeclarationsAndUsesOnePhysicalCalculationPath() {
        var a=customAbilities();
        var p=conditions(condition("frozen_transport","\"loss\":{\"grace_ticks\":20,\"interval_ticks\":20,\"amount\":1}")).compile();
        var rules=new TransportSnapshot(1,p,a.capabilities(),a.thermalControl(),TransportCalibration.DEFAULT);
        var frozen=TransportJson.writeSnapshot(rules);
        assertTrue(frozen.has("abilities")); assertFalse(frozen.has("transport_capabilities")); assertFalse(frozen.has("thermal_control"));
        assertEquals(rules,TransportJson.snapshot(frozen,"saved"));
        var initial=TransportEvaluator.initialize(rules,at(0));
        var settings=rules.defaultSettings();
        var result=TransportEvaluator.observe(rules,settings,initial,at(20),100);
        assertEquals(0,result.lostAmount());
        assertEquals(TransportEvaluator.Risk.PROTECTED,result.risks().get(TransportState.Factor.FROZEN_EXPOSURE));
        var session=new TransportSession(rules,settings,result.state(),TransportImpactSampler.State.INITIAL);
        var restored=TransportJson.restoreSession(TransportJson.writeSession(session),"saved");
        assertFalse(restored.quarantined()); assertEquals(rules,restored.value().rules());
        frozen.add("transport_capabilities",new JsonObject());
        assertTrue(TransportJson.restoreSnapshot(frozen,"bad").quarantined());
    }
    @Test void numericAbilityLabelsDescribeFrozenValuesInsteadOfFakeLevelZero() {
        var c=customAbilities().capabilities(); var labels=TransportLabels.capabilities(c,false);
        assertEquals(6,labels.size());
        assertTrue(labels.stream().anyMatch(l->l.endsWith("cushioning/0.4")));
        assertTrue(labels.stream().anyMatch(l->l.endsWith("thermal_control/grade/3")));
        for(var label:labels) assertNotNull(TransportLabels.description(label));
        assertEquals(labels,TransportLabels.parse(String.join(",",labels)));
        assertNull(TransportLabels.description("cargoverse:transport/type/thermal_control/NaN/80/0.3"));
        assertNull(TransportLabels.description("cargoverse:transport/type/unknown/1"));
    }
    @Test void explanationUsesNativeUnitsAndFrozenParameters() {
        var c=conditions(condition("volatile","\"loss\":{\"grace_ticks\":20,\"interval_ticks\":100,\"amount\":1000}"));
        assertEquals(List.of("1","20","100","1000","mB"),TransportTypes.explanation(c.entries().getFirst(),"mB").arguments());
    }
    @Test void warmTransportUsesTheStandardExposureSchedule() {
        var c=conditions(condition("warm_transport","\"loss\":{\"grace_ticks\":20,\"interval_ticks\":20,\"amount\":1}"));
        var p=c.compile(); assertEquals(c,conditions(TransportConfiguration.write(c).toString()));
        var rules=snapshot(p); var initial=TransportEvaluator.initialize(rules,at(0));
        var first=TransportEvaluator.observe(rules,OFF,initial,at(20),100);
        assertEquals(0,first.lostAmount()); assertEquals(0,first.state().violationTimers().get(TransportState.Factor.WARM_EXPOSURE).graceRemaining());
        var second=TransportEvaluator.observe(rules,OFF,first.state(),at(40),100);
        assertEquals(1,second.lostAmount());
        assertEquals(p,TransportJson.properties(TransportJson.writeProperties(p),"saved"));
    }
    @Test void registeredZeroPhysicalBoundariesAreActiveAndUseTheCommonSnapshotAdapter() {
        var p=conditions("{\"cargoverse:light_sensitive\":{\"max_light\":0,"+LOSS+"},\"cargoverse:pressure_sensitive\":{\"max_y\":0,"+LOSS+"}}").compile();
        assertFalse(p.equals(TransportProperties.NONE)); assertEquals(0,p.pressure().max()); assertEquals(0,p.lightExposure().max());
        var id=ResourceLocation.parse("test:solid/sample");
        var frozen=json("{\"schema_version\":3,\"cargo_class\":\"solid\",\"unit_mass\":0.1,\"decal\":\"cargoverse:decal_none\",\"admission_policy\":\"standard\",\"transport_requirements\":[]}");
        frozen.add("transport",TransportJson.writeProperties(p));
        var profile=cn.or15.cargoverse.cargo.transport.ItemTransportProfile.fromSnapshot(id,frozen);
        assertEquals(p,profile.snapshot().properties());
        var rules=snapshot(p); var first=TransportEvaluator.initialize(rules,observation(0,null,null,false,1,false));
        assertEquals(1,TransportEvaluator.observe(rules,OFF,first,observation(20,null,null,false,1,false),100).lostAmount());
    }
    @Test void sourceSchemaIsExplicitAndOldAndNewPropertiesCannotStack() {
        var o=json("{\"schema_version\":3,\"form\":\"solid\",\"mass_per_item\":0.1,\"decal\":\"cargoverse:none\",\"admission_policy\":\"standard\",\"transport_conditions\":"+condition("powder",""+LOSS)+"}");
        var item=ItemPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/stone"),o);
        assertEquals(1,item.properties().containment().requiredLevel());
        o.add("transport",new JsonObject()); assertThrows(IllegalArgumentException.class,()->ItemPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/stone"),o));
        o.remove("transport"); o.addProperty("schema_version",2);
        assertThrows(IllegalArgumentException.class,()->ItemPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/stone"),o));
    }
    @Test void fluidPropertiesShareExactlyTheSameTypedCompiler() {
        var o=json("{\"schema_version\":3,\"form\":\"liquid\",\"mass_per_bucket\":1,\"decal\":\"cargoverse:none\",\"transport_conditions\":"+condition("volatile",""+LOSS)+"}");
        var fluid=FluidPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:liquid/water"),o);
        assertEquals(1,fluid.snapshot().properties().sealing().requiredLevel());
    }
    @Test void containerAuthoringCannotSilentlyIgnoreNewFieldsOrMergeWithOldOnes() throws Exception {
        var path=Path.of("src/main/resources/data/cargoverse/cargo_containers/aui/atlas_sd_s.json");
        var o=json(Files.readString(path)); o.remove("transport_capabilities");
        o.add("abilities",TransportConfiguration.write(customAbilities().capabilities().declarations()));
        var definition=CargoContainerDefinition.fromJson(ResourceLocation.parse("cargoverse:aui/atlas_sd_s"),o);
        assertEquals(.37,TransportAbilityResponse.velocityToleranceBonus(definition.transportCapabilities(),TransportCalibration.DEFAULT));
        o.add("transport_capabilities",new JsonObject());
        assertThrows(IllegalArgumentException.class,()->CargoContainerDefinition.fromJson(ResourceLocation.parse("cargoverse:aui/atlas_sd_s"),o));
        o.remove("transport_capabilities"); o.addProperty("abilties",true);
        assertThrows(IllegalArgumentException.class,()->CargoContainerDefinition.fromJson(ResourceLocation.parse("cargoverse:aui/atlas_sd_s"),o));
    }
    @Test void duplicateKeysFailAtTheStreamBoundaryIncludingEscapedNames() throws Exception {
        for(String source:List.of("{\"a\":1,\"a\":2}","{\"x\":[{\"level\":1,\"level\":2}]}","{\"a\":1,\"\\u0061\":2}","{} {}","{unquoted:1}"))
            assertThrows(Exception.class,()->StrictDataJson.read(new StringReader(source)));
        assertEquals(json("{\"a\":1,\"x\":{\"a\":2}}"),StrictDataJson.read(new StringReader("{\"a\":1,\"x\":{\"a\":2}}")));
    }
    @Test void programmaticConstructionCannotBypassRegistrySchemasOrMutateFrozenEntries() {
        var type=TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:cushioning");
        assertThrows(IllegalArgumentException.class,()->new TransportTypes.Abilities(List.of(new TransportTypes.Entry(type,new TransportTypes.Level(1)))));
        assertThrows(IllegalArgumentException.class,()->new TransportTypes.Abilities(List.of(new TransportTypes.Entry(type,new TransportTypes.Scalar(-2)))));
        var entries=new ArrayList<>(customAbilities().capabilities().declarations().entries());
        var frozen=new TransportTypes.Abilities(entries); entries.clear(); assertEquals(6,frozen.entries().size());
        assertThrows(UnsupportedOperationException.class,()->frozen.entries().clear());
    }
}
