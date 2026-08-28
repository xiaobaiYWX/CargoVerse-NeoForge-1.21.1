package cn.or15.cargoverse.trade.production;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import java.util.*;
import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointProductionResolverTest {
    private TradePointProductionLayout resolve(JsonObject config,CargoDataSet data,JsonObject... lines) {
        var pools = ProductionLinePools.fromJson(Map.of(POOL,pool(lines)),data);
        var definition = definition(config); definition.validatePools(pools);
        return TradePointProductionResolver.resolve(definition,data,pools,RandomSource.create(12));
    }
    private JsonObject configWith(int inputs,int outputs,JsonObject... refs) {
        var config = config();
        config.getAsJsonObject("inventory_profile").getAsJsonObject("input_slots").addProperty("slot_count",inputs);
        config.getAsJsonObject("inventory_profile").getAsJsonObject("output_slots").addProperty("slot_count",outputs);
        for (var ref : refs) config.getAsJsonArray("production_pools").add(ref);
        return config;
    }
    private List<String> ids(TradePointProductionLayout result) { return result.selectedLines().stream().map(ResolvedProductionLine::lineId).toList(); }

    @Test void fixedZeroWeightIsAllowedDuplicateAndLevelGatesAreRespected() {
        var a = line("a",ORE,0);
        var b = line("b",WOOD,1); b.addProperty("min_prosperity_level",1);
        var c = line("c",WOOD,1); c.addProperty("tech_level",3);
        var config = configWith(3,3,fixed("a","b","c"),fixed("a"),random(10));
        assertEquals(List.of("a"),ids(resolve(config,goods(),a,b,c)));
    }
    @Test void inputOutputNeverCrossAndSelfLoopsAreRejected() {
        var config = configWith(3,3,fixed("a","uses_output","outputs_input","self"));
        var result = resolve(config,goods(),
            line("a",ORE,0,"food"),line("uses_output",WOOD,0,"ore"),
            line("outputs_input",FOOD,0),line("self",WOOD,0,"wood"));
        assertEquals(List.of("a"),ids(result));
        assertEquals(Set.of(FOOD),result.inputGoods());
        assertEquals(Set.of(ORE),result.outputGoods());
    }
    @Test void failedCandidateDoesNotLeakInputReservations() {
        var config = configWith(1,3,fixed("bad","valid"));
        var result = resolve(config,goods(),line("bad",ORE,0,"wood","food"),line("valid",ORE,0,"food"));
        assertEquals(List.of("valid"),ids(result));
        assertEquals(Set.of(FOOD),result.inputGoods());
    }
    @Test void fullOutputRejectionAlsoRollsBackInputs() {
        var config = configWith(2,1,fixed("first","bad","last"));
        var result = resolve(config,goods(),line("first",ORE,0),line("bad",WOOD,0,"food"),line("last",ORE,0,"wood"));
        assertEquals(List.of("first","last"),ids(result));
        assertEquals(Set.of(WOOD),result.inputGoods());
    }
    @Test void existingInputIsReusedBeforeLowerTechGlobalCandidate() {
        var expensive = id("addon:energy_fuel/expensive");
        var cheap = id("addon:energy_fuel/cheap");
        var data = data(Map.of(id(ORE),good(1,1),id(WOOD),good(1,1),
            expensive,good(4,50,"exclusive","energy"),cheap,good(0,1,"energy")));
        var result = resolve(configWith(1,2,fixed("a","b")),data,line("a",ORE,0,"exclusive"),line("b",WOOD,0,"energy"));
        assertEquals(Set.of(expensive.toString()),result.inputGoods());
        assertEquals(expensive,result.selectedLines().getLast().inputs().getFirst().cargoGood());
    }
    @Test void newInputPreferenceIsTechThenValueThenClassThenFullId() {
        LinkedHashMap<ResourceLocation,JsonElement> candidates = new LinkedHashMap<>();
        candidates.put(id(ORE),good(0,1));
        candidates.put(id("addon:energy_fuel/expensive"),good(0,20,"energy"));
        candidates.put(id("addon:energy_fuel/high_tech"),good(1,1,"energy"));
        candidates.put(id("addon:anomalous_cargo/a"),good(0,10,"energy"));
        candidates.put(id("addon:none/a"),good(0,10,"energy"));
        candidates.put(id("addon:energy_fuel/z"),good(0,10,"energy"));
        candidates.put(id("addon:energy_fuel/a"),good(0,10,"energy"));
        var config = configWith(2,2,fixed("a"));
        var result = resolve(config,data(candidates),line("a",ORE,0,"energy"));
        assertEquals(Set.of("addon:energy_fuel/a"),result.inputGoods());
        Map<ResourceLocation,JsonElement> reversed = new LinkedHashMap<>();
        candidates.sequencedEntrySet().reversed().forEach(e->reversed.put(e.getKey(),e.getValue()));
        assertEquals(result,resolve(config,data(reversed),line("a",ORE,0,"energy")));
    }
    @Test void randomFillsNewOutputsBeforeReusedOutputRegardlessOfWeight() {
        var config = configWith(2,2,fixed("first"),random(1));
        var result = resolve(config,goods(),line("first",ORE,0),line("reused",ORE,1e100,"food"),line("new",WOOD,1));
        assertEquals(List.of("first","new"),ids(result));
    }
    @Test void outputFullAllowsReuseUntilBothSidesFullThenStopsEvenForFixedLines() {
        var config = configWith(1,1,fixed("first"),random(10),fixed("later"));
        var result = resolve(config,goods(),line("first",ORE,0),line("reused",ORE,1,"food"),line("later",ORE,0,"food"));
        assertEquals(List.of("first","reused"),ids(result));
    }
    @Test void outputNotFullDoesNotFallbackToReusedOutputWhenNoExpansionExists() {
        var result = resolve(configWith(2,2,fixed("first"),random(10)),goods(),line("first",ORE,0),line("same",ORE,1,"food"));
        assertEquals(List.of("first"),ids(result));
    }
    @Test void poolReferencesRespectArrayOrderAndNamespaces() {
        var firstPool = id("addon:resource/general/other");
        var config = configWith(0,1,random(1),fixed("fixed"));
        var pools = ProductionLinePools.fromJson(Map.of(
            POOL,pool(line("random",ORE,1),line("fixed",WOOD,0)),
            firstPool,pool(line("fixed",FOOD,0))),goods());
        var result = TradePointProductionResolver.resolve(definition(config),goods(),pools,RandomSource.create(1));
        assertEquals(List.of("random"),ids(result));
        config = configWith(0,3,fixed("fixed"));
        var ref = fixed("fixed"); ref.addProperty("pool",firstPool.toString()); config.getAsJsonArray("production_pools").add(ref);
        result = TradePointProductionResolver.resolve(definition(config),goods(),pools,RandomSource.create(1));
        assertEquals(2,result.selectedLines().size());
    }
    @Test void inputFullStillAllowsNewOutputThatReusesInput() {
        var result = resolve(configWith(1,2,fixed("first"),random(10)),goods(),line("first",ORE,0,"food"),line("next",WOOD,1,"food"));
        assertEquals(List.of("first","next"),ids(result));
    }
}
