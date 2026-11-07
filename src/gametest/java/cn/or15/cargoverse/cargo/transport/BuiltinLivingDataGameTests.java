package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class BuiltinLivingDataGameTests {
    @GameTest(template="rail_empty", timeoutTicks=100)
    public static void allVanillaMobsExceptTwoBossesHaveUsableNativeProperties(GameTestHelper h) throws Exception {
        var data=CargoDataReloadListener.INSTANCE.get();
        var rows=new com.google.gson.JsonArray();
        for(var id:BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if(!id.getNamespace().equals("minecraft")) continue;
            var type=BuiltInRegistries.ENTITY_TYPE.get(id);
            if(type==EntityType.WITHER || type==EntityType.ENDER_DRAGON) {
                h.assertTrue(data.entityProperties(id).isEmpty(),"Boss unexpectedly configured: "+id); continue;
            }
            var entity=type.create(h.getLevel());
            if(!(entity instanceof Mob mob)) continue;
            var property=data.entityProperties(id).orElseThrow(()->new IllegalStateException("Missing mob: "+id));
            h.assertTrue(!type.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                && !type.is(net.neoforged.neoforge.common.Tags.EntityTypes.CAPTURING_NOT_SUPPORTED)
                && !type.is(net.neoforged.neoforge.common.Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED),"Native exclusion tag: "+id);
            h.assertTrue(mob.canChangeDimensions(h.getLevel(),h.getLevel()),"Native dimension restriction: "+id);
            h.assertTrue(property.spaceUnits()<=64 && property.spaceUnits()>0,"No available slot scale: "+id);
            double mass=property.transport().unitMass();
            h.assertTrue(Math.abs(mass*10-Math.rint(mass*10))<1e-8,"Mass precision: "+id);
            mob.setCustomName(net.minecraft.network.chat.Component.literal("transport-"+id.getPath()));
            var captured=LivingCargoEntity.capture(mob);
            var restored=EntityType.loadEntityRecursive(captured.data(),h.getLevel(),e->e);
            h.assertTrue(restored instanceof Mob && restored.getUUID().equals(mob.getUUID())
                && restored.getCustomName().equals(mob.getCustomName()),"Native round trip: "+id);
            var chamber=new LivingChamber(65536,1048576,property.environment());
            h.assertTrue(chamber.accepts(captured,property.environment()),"Payload exceeds chamber budget: "+id);
            h.assertTrue(!chamber.accepts(captured,property.environment().equals("land")?"water":"land"),"Habitat mismatch accepted: "+id);
            var row=new com.google.gson.JsonObject();row.addProperty("id",id.toString());row.addProperty("environment",property.environment());
            row.addProperty("mass",mass);row.addProperty("slots",property.spaceUnits());rows.add(row);
        }
        h.assertTrue(rows.size()==80,"Vanilla Mob coverage changed: "+rows.size());
        var output=java.nio.file.Path.of("../build/living-data-refinement/registry-validation.json");
        java.nio.file.Files.createDirectories(output.getParent());
        java.nio.file.Files.writeString(output,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(rows));
        h.succeed();
    }
}
