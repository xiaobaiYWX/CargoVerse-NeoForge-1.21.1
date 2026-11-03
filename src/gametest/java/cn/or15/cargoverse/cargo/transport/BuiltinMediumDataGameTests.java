package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import com.google.gson.*;
import java.nio.file.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class BuiltinMediumDataGameTests {
    @GameTest(template="rail_empty", timeoutTicks=100, batch="content_registry")
    public static void exportRegistryAndStructuralMass(GameTestHelper helper) throws Exception {
        var report=new JsonObject();
        var fluids=new JsonArray();
        for(var id:new java.util.TreeSet<>(BuiltInRegistries.FLUID.keySet())) {
            var row=new JsonObject(); row.addProperty("id",id.toString());
            var fluid=BuiltInRegistries.FLUID.get(id);
            if(fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing)
                row.addProperty("source",BuiltInRegistries.FLUID.getKey(flowing.getSource()).toString());
            else row.addProperty("source",id.toString());
            fluids.add(row);
        }
        report.add("fluids",fluids);
        var containers=new JsonArray();
        for(var definition:CargoDataReloadListener.INSTANCE.get().containers()) {
            var row=new JsonObject();
            var preview=cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot.readTemplate(helper.getLevel(),definition.template());
            helper.assertTrue(!preview.blocks().isEmpty(),"Missing structure "+definition.id());
            row.addProperty("id",definition.id().toString());
            row.addProperty("template",definition.template().toString());
            row.addProperty("structure_mass",preview.mass());
            row.addProperty("configured_mass",definition.emptyMass());
            row.addProperty("effective_empty_mass",Math.max(preview.mass(),definition.emptyMass()));
            containers.add(row);
        }
        report.add("containers",containers);
        var path=Path.of("../build/reports/transport/medium-registry.json");
        Files.createDirectories(path.getParent());
        Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(report));
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=100, batch="content_registry")
    public static void registeredFluidsAndLivingPayloadsUseReviewedNativeUnits(GameTestHelper helper) throws Exception {
        var data=CargoDataReloadListener.INSTANCE.get();
        var resources=helper.getLevel().getServer().getResourceManager();
        int fluids=0;
        for(var entry:resources.listResources("cargoverse_fluid_properties",id->id.getPath().endsWith(".json")).entrySet()) {
            var file=entry.getKey();
            var profile=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(file.getNamespace(),
                file.getPath().substring("cargoverse_fluid_properties/".length(),file.getPath().length()-5));
            JsonObject json;
            try(var reader=entry.getValue().openAsReader()){json=JsonParser.parseReader(reader).getAsJsonObject();}
            var property=cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition.fromJson(profile,json);
            helper.assertTrue(json.get("schema_version").getAsInt()==3,"Old fluid format");
            helper.assertTrue(BuiltInRegistries.FLUID.containsKey(property.fluid()),"Unknown fluid");
            helper.assertTrue(data.fluidTransport(property.fluid()).equals(property.snapshot()),"Unpublished fluid properties");
            var fluid=BuiltInRegistries.FLUID.get(property.fluid());
            if(fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing) {
                var source=data.fluidTransport(BuiltInRegistries.FLUID.getKey(flowing.getSource()));
                helper.assertTrue(source.massPerBucket()==property.snapshot().massPerBucket()
                    &&source.properties().equals(property.snapshot().properties()),"Source/flowing mismatch");
            }
            for(var condition:json.getAsJsonObject("transport_conditions").entrySet()) {
                var params=condition.getValue().getAsJsonObject();
                if(params.has("loss")) helper.assertTrue(params.getAsJsonObject("loss").get("amount").getAsInt()==125,
                    "Fluid losses must retain the reviewed 1/8 bucket amount");
            }
            fluids++;
        }
        helper.assertTrue(fluids==18 && BuiltInRegistries.FLUID.keySet().size()==19,"Fluid coverage changed");
        for(String name:java.util.List.of("chicken","rabbit","pig","sheep","goat","cow","mooshroom","zombie")) {
            var id=net.minecraft.resources.ResourceLocation.parse("minecraft:"+name);
            var definition=data.entityProperties(id).orElseThrow();
            helper.assertTrue(definition.environment().equals("land"),"Unexpected water admission");
            var entity=(net.minecraft.world.entity.Mob)BuiltInRegistries.ENTITY_TYPE.get(id).create(helper.getLevel());
            entity.setCustomName(net.minecraft.network.chat.Component.literal("Roundtrip-"+name));
            entity.setHealth(Math.min(3,entity.getMaxHealth()));
            var individual=cn.or15.cargoverse.cargo.entity.LivingCargoEntity.capture(entity);
            var payload=new cn.or15.cargoverse.cargo.entity.LivingCargoLoad(
                new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(id),java.util.List.of(individual),
                definition.spaceUnits(),definition.transport(),new cn.or15.cargoverse.cargo.entity.LivingChamber(65536,1048576,"land"),
                initializedSession(definition.transport().properties()));
            var restored=(cn.or15.cargoverse.cargo.entity.LivingCargoLoad)cn.or15.cargoverse.cargo.content.CargoContentCodec.decode(
                cn.or15.cargoverse.cargo.content.CargoContentCodec.encode(payload),helper.getLevel().registryAccess());
            helper.assertTrue(restored.cargoMass()==definition.transport().unitMass()
                &&restored.usedSpace()==definition.spaceUnits(),"Mass/space was not frozen");
            var mob=(net.minecraft.world.entity.Mob)net.minecraft.world.entity.EntityType.loadEntityRecursive(
                restored.entities().getFirst().data(),helper.getLevel(),e->e);
            helper.assertTrue(mob!=null &&mob.getUUID().equals(entity.getUUID())
                &&mob.getHealth()==entity.getHealth() &&mob.getCustomName().equals(entity.getCustomName()),"Native living state lost");
            helper.assertTrue(restored.damageAll(1).cargoMass()==restored.cargoMass(),"Injury incorrectly removed mass");
        }
        helper.assertTrue(data.entityProperties(net.minecraft.resources.ResourceLocation.parse("minecraft:cod")).isEmpty(),
            "Aquatic transport opened prematurely");
        helper.succeed();
    }
    private static TransportSession initializedSession(TransportProperties properties) {
        var draft = TransportSession.draft(properties);
        var observation = new TransportObservation(0, "station", 20.0, 1.0, false, 0, false, null, 0.0, 50.0);
        var state = TransportEvaluator.initialize(draft.rules(), draft.settings(), observation);
        return new TransportSession(draft.rules(), draft.settings(), state, draft.impactSampler());
    }
}
