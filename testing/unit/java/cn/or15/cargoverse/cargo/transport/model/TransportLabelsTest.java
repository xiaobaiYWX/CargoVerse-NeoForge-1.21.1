package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportLabelsTest {
    @Test void abilityIconNamesUseDeclaredGradesInsteadOfResponseParameters() {
        var codes = java.util.Map.ofEntries(
            java.util.Map.entry("containment/1", "1"),
            java.util.Map.entry("sealing/2", "2"),
            java.util.Map.entry("pressure_control/20/60/1", "1"),
            java.util.Map.entry("humidity_control/20/60/1/grade/2", "2"),
            java.util.Map.entry("cushioning/37/grade/3", "3"),
            java.util.Map.entry("orientation_control", "1"),
            java.util.Map.entry("vacuum_insulation/240", "1"),
            java.util.Map.entry("thermal_control/-20/60/2/grade/3", "3"),
            java.util.Map.entry("light_blocking/15", "1"),
            java.util.Map.entry("internal_lighting/12", "1"));
        for (var entry : codes.entrySet()) {
            String name = entry.getKey().split("/")[0];
            var line = TransportLabels.iconName("cargoverse:transport/type/" + entry.getKey());
            assertEquals("transport.cargoverse.type.ability." + name + ".label", line.key());
            assertEquals(List.of(entry.getValue()), line.arguments());
        }
        var legacy = TransportLabels.iconName("cargoverse:transport/capability/insulation/2");
        assertEquals("transport.cargoverse.type.ability.vacuum_insulation.label", legacy.key());
        assertEquals(List.of("2"), legacy.arguments());
        String condition = "cargoverse:transport/property/fragile";
        assertEquals(TransportLabels.description(condition), TransportLabels.iconName(condition));
        assertNull(TransportLabels.iconName("cargoverse:transport/type/sealing/9"));
        assertNull(TransportLabels.iconName(null));
    }

    @Test void noDemandNeverCreatesALabelAndLegacyNamesDoNotProduceCapabilities() {
        assertTrue(TransportLabels.properties(TransportProperties.NONE).isEmpty());
        assertTrue(TransportLabels.capabilities(TransportCapabilities.NONE,false).isEmpty());
        assertEquals(6,TransportLabels.capabilities(TransportCapabilities.NONE,true).size());
        assertTrue(TransportLabels.parse("cargoverse:fragile,cargoverse:flammable").isEmpty());
        assertNull(TransportLabels.description("cargoverse:transport/capability/sealing/3"));
        assertNull(TransportLabels.description("cargoverse:transport/capability/cushioning/4"));
        assertNull(TransportLabels.description("other:transport/property/fragile"));
    }
    @Test void displayTokensCarryNumericalValuesWithoutOldIdsOrFixedFiveSlotTruncation() {
        var caps=new TransportCapabilities(2,2,3,3,3,3);
        var codes=TransportLabels.capabilities(caps,false);
        assertEquals(6,codes.size()); assertEquals(codes,TransportLabels.parse(String.join(",",codes)));
        var line=TransportLabels.description(codes.get(2));
        assertEquals(TransportPresentation.PREFIX+"capability.cushioning",line.key());
        assertEquals(List.of("3"),line.arguments());
        var seen=new HashSet<String>();
        for(long tick:List.of(0L,60L)) for(int slot=0;slot<5;slot++) {
            var code=TransportLabels.visible(codes,slot,5,tick); if(code!=null) seen.add(code);
        }
        assertEquals(new HashSet<>(codes),seen);
        assertNull(TransportLabels.visible(codes,0,0,0));
        assertNull(TransportLabels.visible(codes,0,5,-1));
    }
    @Test void protectedCargoKeepsItsPropertyButTheContainerNeverReceivesThatProperty() {
        var p=new TransportProperties(null,null,new TransportProperties.Impact(3,1),null,null,null,null,null);
        var codes=TransportLabels.properties(p);
        assertEquals(List.of("cargoverse:transport/property/fragile"),codes);
        assertEquals("fragile",TransportLabels.decalArtwork(codes.getFirst()));
        assertEquals(TransportPresentation.Trait.FRAGILE.key(),TransportLabels.description(codes.getFirst()).key());
        assertTrue(TransportLabels.capabilities(new TransportCapabilities(0,0,3,0,0,0),false).stream().noneMatch(c->c.contains("fragile")));
    }
    @Test void numericLightAndTemperatureZeroAreNotMissingDemand() {
        var p=properties("""
            {"light_exposure":{"max":0,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "temperature":{"min":0,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}}}
            """);
        assertEquals(2,TransportLabels.properties(p).size());
    }
    @Test void existingAndRegisteredAbilityTokensUseTheSameCustomArtwork() {
        var cushioning=TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:cushioning").artwork();
        assertEquals(TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:cushioning").artwork(3),TransportLabels.artwork("cargoverse:transport/capability/cushioning/3"));
        assertEquals(cushioning,TransportLabels.artwork("cargoverse:transport/type/cushioning/37"));
        var insulation=TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:vacuum_insulation").artwork();
        assertEquals(TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:vacuum_insulation").artwork(2),TransportLabels.artwork("cargoverse:transport/capability/insulation/2"));
        assertEquals(insulation,TransportLabels.artwork("cargoverse:transport/type/vacuum_insulation/123.4"));
        assertNull(TransportLabels.artwork("cargoverse:transport/type/unknown/1"));
        assertNull(TransportLabels.artwork("cargoverse:transport/type/containment/0"));
        assertNull(TransportLabels.artwork("cargoverse:transport/capability/sealing/0"));
        assertEquals(TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:containment").artwork(2),
            TransportLabels.artwork("cargoverse:transport/type/containment/2"));
        assertEquals(TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:light_blocking").artwork(),
            TransportLabels.artwork("cargoverse:transport/capability/light_blocking/3"));
    }
    @Test void currentCargoLabelsAndWarningDecalsUseTheSameConditionArtwork() {
        assertEquals(TransportTypes.require(TransportTypes.Side.CONDITION,"cargoverse:fragile").artwork(),
            TransportLabels.artwork("cargoverse:transport/property/fragile"));
        var pressure=TransportTypes.require(TransportTypes.Side.CONDITION,"cargoverse:pressure_sensitive").artwork();
        for(String name:List.of("low_pressure","high_pressure","pressure_sensitive"))
            assertEquals(pressure,TransportLabels.artwork("cargoverse:transport/property/"+name));
        assertEquals(TransportTypes.require(TransportTypes.Side.CONDITION,"cargoverse:perishable").artwork(),
            TransportLabels.artwork("cargoverse:transport/property/perishable_refrigerate"));
        // Direct liquid-water damage is not the new humidity condition; keep its existing fallback picture.
        assertNull(TransportLabels.artwork("cargoverse:transport/property/water_sensitive"));
        assertEquals("fragile",TransportLabels.decalArtwork("cargoverse:transport/property/fragile"));
        for(String name:List.of("keep_upright","keep_dry","frozen_transport","cold_sensitive","heat_sensitive",
            "light_sensitive","requires_light"))
            assertEquals(name,TransportLabels.decalArtwork("cargoverse:transport/property/"+name));
        for(String name:List.of("fragments","powder","volatile"))
            assertEquals(name,TransportLabels.decalArtwork("cargoverse:transport/property/"+name));
        for(String name:List.of("scattering","liquid_tight","gas_tight","containment_required","sealing_required"))
            assertNull(TransportLabels.description("cargoverse:transport/property/"+name));
        for(String name:List.of("low_pressure","high_pressure","pressure_sensitive"))
            assertEquals("pressure_sensitive",TransportLabels.decalArtwork("cargoverse:transport/property/"+name));
        assertEquals("perishable",TransportLabels.decalArtwork("cargoverse:transport/property/perishable_refrigerate"));
        assertEquals("",TransportLabels.decalArtwork("cargoverse:transport/capability/containment/2"));
        assertEquals("",TransportLabels.decalArtwork("cargoverse:transport/type/cushioning/12"));
        assertEquals("",TransportLabels.decalArtwork("cargoverse:transport/property/temperature_sensitive"));
    }
}
