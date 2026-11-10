package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

class TransportEnvironmentControlTest {
    private static final String LOSS="\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}";
    private static TransportSnapshot rules(String conditions,String abilities) {
        var p=TransportConfiguration.conditions(JsonParser.parseString(conditions),"test.conditions").compile();
        var c=TransportConfiguration.abilities(JsonParser.parseString(abilities),"test.abilities").compile();
        return new TransportSnapshot(1,p,c.capabilities(),c.thermalControl(),TransportCalibration.DEFAULT);
    }
    private static TransportObservation sample(long tick,double temperature,double pressure,Double humidity,int light) {
        return new TransportObservation(tick,"test:world/body",temperature,pressure,false,light,false,null,null,humidity);
    }
    private static TransportState inside(TransportObservation old,Double t,Double p,Double h) {
        return new TransportState(new TransportInteriorState(t,p,h,old.brightness(),TransportInteriorState.Structure.UNKNOWN),0,Map.of(),0,false,old);
    }
    private static String dry() { return "{\"cargoverse:keep_dry\":{\"max_humidity\":50,"+LOSS+"}}"; }
    private static String dryer() { return "\"cargoverse:humidity_control\":{\"supported_modes\":[\"dehumidifying\"],\"target_min\":0,\"target_max\":100,\"rate_per_second\":2}"; }

    @Test void biomeHumidityWeatherAndWaterAreExternalInputsNotTemperatureDerived() {
        for(double[] pair:new double[][]{{0,20},{.4,44},{.8,68},{.9,74},{-1,20},{2,80}})
            assertEquals(pair[1],TransportEnvironmentSampler.humidityIndex(pair[0],Biome.Precipitation.NONE,false),1e-9);
        assertEquals(90,TransportEnvironmentSampler.humidityIndex(.4,Biome.Precipitation.RAIN,false));
        assertEquals(80,TransportEnvironmentSampler.humidityIndex(.4,Biome.Precipitation.SNOW,false));
        assertEquals(100,TransportEnvironmentSampler.humidityIndex(.4,Biome.Precipitation.RAIN,true));
        var roof=new TransportEnvironmentSampler.Raw(0,"test:world",0,64,0,0.5,0,false,false,0,1.0,.4,Biome.Precipitation.RAIN);
        assertEquals(90,roof.humidity()); // No sky visibility or actual rain contact is needed.
        var hot=new TransportEnvironmentSampler.Raw(0,"test:world",0,64,0,2.0,15,false,true,15,1.0,.4,Biome.Precipitation.RAIN);
        assertEquals(roof.humidity(),hot.humidity());
    }
    @Test void localWeatherOnlyChangesHumidityAndTemperatureNeedsNoWeatherInput() {
        for(var weather:Biome.Precipitation.values()) {
            var raw=new TransportEnvironmentSampler.Raw(0,"test:world",0,64,0,1.0,15,false,false,15,1.0,.4,weather);
            assertEquals(50,raw.temperature(TransportCalibration.DEFAULT));
            assertEquals(weather==Biome.Precipitation.RAIN?90:weather==Biome.Precipitation.SNOW?80:44,raw.humidity());
        }
        var noWeather=new TransportEnvironmentSampler.Raw(0,"test:world",0,64,0,1.0,15,false,false,15,1.0);
        assertEquals(50,noWeather.temperature(TransportCalibration.DEFAULT)); assertNull(noWeather.humidity());
    }
    @Test void sealOneHumidityDifferenceHalvesInFiveMinutesWithoutInstantWetness() {
        var r=rules(dry(),"{\"cargoverse:sealing\":{\"level\":1}}");
        var s=inside(sample(0,40,1,90.0,0),null,null,30.0);
        for(int tick=20;tick<=6000;tick+=20) {
            var result=TransportEvaluator.observe(r,OFF,s,sample(tick,40,1,90.0,0),10000);
            s=result.state();
            if(tick==20) assertTrue(s.interior().humidity()>30 && s.interior().humidity()<31);
        }
        assertEquals(60,s.interior().humidity(),1e-9);
    }
    @Test void waterBoundaryStillAllowsSealingAndDryingToWork() {
        var loose=rules(dry(),"{}");
        var sealed=rules(dry(),"{\"cargoverse:sealing\":{\"level\":2},"+dryer()+"}");
        var old=sample(0,40,1,100.0,0); var now=sample(20,40,1,100.0,0);
        var s=inside(old,null,null,60.0);
        var passive=TransportEvaluator.observe(loose,OFF,s,now,1000);
        var slow=TransportEvaluator.observe(sealed,OFF,s,now,1000);
        var active=TransportEvaluator.observe(sealed,sealed.defaultSettings(),s,now,1000);
        assertTrue(passive.state().interior().humidity()<100);
        assertTrue(slow.state().interior().humidity()<passive.state().interior().humidity());
        assertTrue(active.state().interior().humidity()<60);
        assertEquals(TransportCapabilities.Mode.AUTOMATIC,sealed.defaultSettings().mode());
    }
    @Test void activeOutputIsConstantAndNotMultipliedByThePassiveValve() {
        var r=rules(dry(),"{"+dryer()+"}");
        var output=TransportControls.scalar(r,r.defaultSettings(),"humidity");
        assertEquals(-.1,output.perTick(80,0));
        assertEquals(-.1,output.perTick(60,0));
        var almost=TransportDynamics.humidity(50.1,50,20,2,r,r.defaultSettings());
        assertEquals(50,almost.getLast().end(),1e-10);
    }
    @Test void noDemandStaysIdleAndSafeBandDoesNotCauseUnnecessaryHeating() {
        var c="{\"cargoverse:thermal_control\":{\"supported_modes\":[\"cooling\",\"heating\"],\"target_min\":0,\"target_max\":100,\"rate_per_second\":10}}";
        var none=rules("{}",c);
        assertNull(TransportControls.temperature(none,none.defaultSettings(),40).minimum());
        var r=rules("{\"cargoverse:heat_sensitive\":{\"max_temperature\":60,"+LOSS+"}}",c);
        var result=TransportEvaluator.observe(r,r.defaultSettings(),inside(sample(0,50,1,null,0),40.0,null,null),sample(20,50,1,null,0),100);
        assertEquals(50+(40-50)*Math.exp(-20.0/1200),result.state().internalTemperature(),1e-10);
    }
    @Test void thermalControlIsAutomaticEvenForOneDirectionAndPreferredTargetsAreExecutable() {
        var r=rules("{\"cargoverse:heat_sensitive\":{\"max_temperature\":60,\"preferred_target\":30,"+LOSS+"}}",
            "{\"cargoverse:thermal_control\":{\"supported_modes\":[\"cooling\"],\"target_min\":0,\"target_max\":80,\"rate_per_second\":2}}");
        var old=sample(0,40,1,null,0); var s=TransportEvaluator.initialize(r,old);
        assertEquals(40,s.internalTemperature()); // Automatic does not pre-cool on load.
        var result=TransportEvaluator.observe(r,r.defaultSettings(),s,sample(20,40,1,null,0),100);
        assertTrue(result.state().internalTemperature()<39);
        assertEquals(30,TransportControls.temperature(r,r.defaultSettings(),40).maximum());
        var copied=TransportJson.snapshot(TransportJson.writeSnapshot(r),"saved");
        assertEquals(r,copied);
    }
    @Test void unreachableDeviceRangeDoesNotMoveSafeCargoTowardAnUnsafeTarget() {
        var r=rules("{\"cargoverse:cold_sensitive\":{\"min_temperature\":10,"+LOSS+"},\"cargoverse:heat_sensitive\":{\"max_temperature\":20,"+LOSS+"}}",
            "{\"cargoverse:thermal_control\":{\"supported_modes\":[\"heating\",\"cooling\"],\"target_min\":30,\"target_max\":80,\"rate_per_second\":10}}");
        var output=TransportControls.temperature(r,r.defaultSettings(),15);
        assertEquals(0,output.perTick(15,0));
        var next=TransportEvaluator.observe(r,r.defaultSettings(),TransportEvaluator.initialize(r,sample(0,15,1,null,0)),sample(20,15,1,null,0),100);
        assertEquals(15,next.state().internalTemperature());
    }
    @Test void containmentAddsWeakInsulationAndDedicatedInsulationWinsWithoutStacking() {
        double previous=0;
        for(int level=0;level<=2;level++) {
            var c=new TransportCapabilities(level,0,0,0,0,0);
            double tau=TransportAbilityResponse.thermal(c,TransportCalibration.DEFAULT).exchangeTauTicks();
            assertTrue(tau>previous); previous=tau;
        }
        assertTrue(previous<TransportCalibration.DEFAULT.thermalTauTicks().get(1));
        var r=rules("{}","{\"cargoverse:containment\":{\"level\":2},\"cargoverse:vacuum_insulation\":{\"exchange_time_seconds\":200}}");
        assertEquals(4000,TransportAbilityResponse.thermal(r.capabilities(),r.calibration()).exchangeTauTicks());
    }
    @Test void pressureDifferenceIsFiniteAndHalfLifeIsNotTau() {
        var r=rules("{\"cargoverse:pressure_sensitive\":{\"min_pressure\":0,"+LOSS+"}}","{}");
        var path=TransportDynamics.pressure(1,0,100,r,OFF);
        assertEquals(.5,path.getLast().end(),1e-12);
        var sealed=rules("{\"cargoverse:pressure_sensitive\":{\"min_pressure\":0,"+LOSS+"}}","{\"cargoverse:sealing\":{\"level\":2}}");
        assertEquals(.5,TransportDynamics.pressure(1,0,12000,sealed,OFF).getLast().end(),1e-12);
    }
    @Test void largePressureDifferenceDoesNotOpenGasTightHumidityOrSealingProtection() {
        var r=rules("{\"cargoverse:keep_dry\":{\"max_humidity\":100,"+LOSS+"},\"cargoverse:volatile\":{"+LOSS+"},\"cargoverse:pressure_sensitive\":{\"min_pressure\":0,"+LOSS+"}}",
            "{\"cargoverse:sealing\":{\"level\":2}}");
        var old=sample(0,40,.1,100.0,0);
        var result=TransportEvaluator.observe(r,OFF,inside(old,null,1.0,30.0),sample(20,40,.1,100.0,0),100);
        assertEquals(100+(30-100)*Math.pow(2,-20.0/24000),result.state().interior().humidity(),1e-10);
        assertEquals(0,result.lostAmount());
        var unknown=TransportEvaluator.observe(r,OFF,result.state(),new TransportObservation(40,"test:world/body",40.0,null,false,0,false,null,null,100.0),100);
        assertEquals(TransportEvaluator.Risk.UNKNOWN,unknown.risks().get(PRESSURE));
        assertEquals(TransportEvaluator.Risk.SAFE,unknown.risks().get(SEALING));
        assertTrue(unknown.state().interior().humidity()>result.state().interior().humidity());
    }
    @Test void pressureControlUsesItsOwnRangeAndRateWithoutAnAdditionalShellLimit() {
        var r=rules("{\"cargoverse:pressure_sensitive\":{\"min_pressure\":1.2,"+LOSS+"}}",
            "{\"cargoverse:sealing\":{\"level\":2},\"cargoverse:pressure_control\":{\"supported_modes\":[\"pressurizing\"],\"target_min\":0,\"target_max\":2,\"rate_per_second\":0.1}}");
        var output=TransportControls.scalar(r,r.defaultSettings(),"pressure");
        assertEquals(1.2,output.minimum(),1e-12);
        assertEquals(.005,output.perTick(.5,0),1e-12);
        var result=TransportDynamics.pressure(.5,.5,200,r,r.defaultSettings());
        assertEquals(1.2,result.getLast().end(),1e-12);
    }
    @Test void lampDirectlySuppliesTheMinimumAfterShadingAndCannotDarkenBrightSun() {
        var r=rules("{\"cargoverse:requires_light\":{\"min_light\":4,"+LOSS+"},\"cargoverse:light_sensitive\":{\"max_light\":8,"+LOSS+"}}",
            "{\"cargoverse:light_blocking\":{\"reduction\":3},\"cargoverse:internal_lighting\":{\"max_light\":7}}");
        assertEquals(4,TransportControls.light(r,r.defaultSettings(),0));
        assertEquals(12,TransportControls.light(r,r.defaultSettings(),15));
        assertEquals(0,TransportControls.light(r,OFF,0));
        var initial=TransportEvaluator.initialize(r,sample(0,40,1,null,0));
        assertEquals(4,initial.interior().light());
        var good=TransportEvaluator.observe(r,r.defaultSettings(),initial,sample(20,40,1,null,0),100);
        assertEquals(0,good.lostAmount());
        var dark=TransportEvaluator.observe(r,OFF,good.state(),sample(40,40,1,null,0),100);
        assertEquals(1,dark.lostAmount()); assertTrue(dark.state().exposure().containsKey(LIGHT_LOWER));
        assertThrows(IllegalArgumentException.class,()->rules("{\"cargoverse:requires_light\":{\"min_light\":9,"+LOSS+"},\"cargoverse:light_sensitive\":{\"max_light\":8,"+LOSS+"}}","{}"));
    }
    @Test void humidityLossUnknownPauseAndDuplicateQueriesUseOneExistingLedger() {
        var r=rules(dry(),"{}"); var old=sample(0,40,1,90.0,0);
        var initial=TransportEvaluator.initialize(r,old);
        var first=TransportEvaluator.observe(r,OFF,initial,sample(20,40,1,90.0,0),100);
        assertEquals(1,first.lostAmount()); assertEquals(1,first.losses().get(HUMIDITY));
        assertEquals(0,TransportEvaluator.observe(r,OFF,first.state(),sample(20,40,1,90.0,0),99).lostAmount());
        var unknown=TransportEvaluator.observe(r,OFF,first.state(),sample(40,40,1,null,0),99);
        assertEquals(0,unknown.lostAmount()); assertEquals(TransportEvaluator.Risk.UNKNOWN,unknown.risks().get(HUMIDITY));
        var resume=TransportEvaluator.observe(r,OFF,unknown.state(),sample(60,40,1,90.0,0),99);
        assertEquals(0,resume.lostAmount());
        assertThrows(IllegalArgumentException.class,()->TransportEvaluator.initialize(r,sample(0,40,1,null,0)));
    }
    @Test void frozenValvesOffChoiceAndHumiditySurviveRestartWithoutRejuvenation() {
        var r=rules(dry(),"{"+dryer()+"}"); var old=sample(0,40,1,90.0,0);
        var first=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,old),sample(20,40,1,90.0,0),100);
        var session=new TransportSession(r,OFF,first.state(),TransportImpactSampler.State.INITIAL);
        var raw=TransportJson.writeSession(session);
        var restored=TransportJson.restoreSession(raw,"test");
        assertFalse(restored.quarantined());
        assertEquals(OFF,restored.value().settings());
        assertEquals(first.state().paused(),restored.value().state());
        assertEquals(r.calibration().exchange(),restored.value().rules().calibration().exchange());
        assertEquals(List.of("transport.cargoverse.property.keep_dry"),TransportPresentation.compactTraitKeys(r.properties()));
        raw.getAsJsonObject("rules").addProperty("format_version",1);
        assertTrue(TransportJson.restoreSession(raw,"old").quarantined());
    }
    @Test void newlyExecutableAbilityLabelsAndConditionsRemainRoundTrippable() {
        var r=rules(dry(),"{"+dryer()+",\"cargoverse:internal_lighting\":{\"max_light\":7}}");
        var labels=TransportLabels.capabilities(r.capabilities(),false);
        assertEquals(labels,TransportLabels.parse(String.join(",",labels)));
        assertNotNull(TransportLabels.artwork(TransportLabels.properties(r.properties()).getFirst()));
    }
}
