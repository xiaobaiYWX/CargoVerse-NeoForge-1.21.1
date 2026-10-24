package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.fluid.*;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** Narrow runtime coverage, without standalone calibration commands or files. */
@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class CargoTransportGameTests {
    private CargoTransportGameTests() {}
    private static ResourceLocation id(String value) { return ResourceLocation.parse(value); }
    private static CargoContainerDefinition definition(boolean liquid) {
        return new CargoContainerDefinition(id("test:numeric_box"),3,id("test:box"),id("test:maker"),"Box","",
            CargoContainerDefinition.SizeClass.S,id("cargoverse:void_byte"),1,100,5,
            Set.of(liquid?CargoClass.LIQUID:CargoClass.SOLID),Map.of(),Set.of(),List.of(),Set.of());
    }
    private static CargoContainerInstance empty(GameTestHelper helper,boolean liquid,BlockPos origin) {
        var d=definition(liquid);
        var equipment=new CargoContainerSnapshot("Box","","test:box","test:maker","S",1,100,5,
            List.of(liquid?"liquid":"solid"),List.of(),"cargoverse:void_byte",0);
        return new CargoContainerInstance(CargoInstanceRepository.get(helper.getLevel()).allocateId(),UUID.randomUUID(),"test",
            d.id().toString(),equipment,CargoLoad.EMPTY,new CargoPhysicalState(helper.getLevel().dimension().location().toString(),
            "","",0,"test:box",origin,1,1,1,1),"active","",0,0,BlockPos.ZERO);
    }
    private static ItemTransportSnapshot itemRules(String transport) {
        return ItemPropertyDefinition.fromJson(id("minecraft:solid/iron_ingot"),properties(transport)).snapshot();
    }
    private static com.google.gson.JsonObject properties(String transport) {
        var json=JsonParser.parseString("""
            {"schema_version":2,"form":"solid","unit_mass":0.1,"decal":"cargoverse:decal_none","admission_policy":"standard"}
            """).getAsJsonObject(); json.add("transport",JsonParser.parseString(transport)); return json;
    }
    private static CargoContainerInstance load(GameTestHelper helper,CargoContainerInstance asset,CargoContent draft,boolean liquid) {
        var content=CargoTransportService.prepare(helper.getLevel(),asset,draft,definition(liquid));
        return asset.withLoad(new CargoLoad(content,new CompoundTag(),100,"active","",0));
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="numeric_transport")
    public static void nativeItemLossIsOnceAndAppendWithdrawalAndReloadKeepState(GameTestHelper helper) {
        var level=helper.getLevel(); var p=helper.absolutePos(new BlockPos(6,2,6));
        level.setBlockAndUpdate(p.west(),Blocks.WATER.defaultBlockState());
        var empty=empty(helper,false,p);
        var rules=itemRules("{\"water_exposure\":{\"loss\":{\"grace_ticks\":0,\"interval_ticks\":1,\"amount\":2}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        var initial=load(helper,empty,ItemCargoLoad.load(new ItemCargoPayload(identity,80),rules,empty.container(),level.getGameTime()),false);
        helper.runAfterDelay(5,()-> {
            var updated=CargoTransportService.environment(level,initial);
            helper.assertTrue(updated.load().units()==70,"pcs damage was not native or elapsed observation was repeated");
            helper.assertTrue(CargoTransportService.environment(level,updated).equals(updated),"Same tick applied loss twice");
            var current=(ItemCargoLoad)updated.load().content();
            var appended=current.append(new ItemCargoPayload(identity,5),rules,updated.container(),level.getGameTime()).load().orElseThrow();
            var prepared=CargoTransportService.prepare(level,updated,appended,definition(false));
            helper.assertTrue(prepared.amount()==75 && prepared.session().equals(current.session()),"Append refreshed numerical state");
            var partial=CargoLoadMutation.remove(updated.load(),5);
            helper.assertTrue(partial.content().session().equals(current.session()),"Partial withdrawal reset session");
            var restored=CargoContentCodec.decode(CargoContentCodec.encode(current),level.registryAccess());
            helper.assertTrue(restored.amount()==70 && restored.session().equals(current.session().paused()),"Restore did not pause without resetting state");
            var ledger=new CargoContainerSavedData(); ledger.put(updated);
            var raw=ledger.save(new CompoundTag(),level.registryAccess());
            var row=raw.getList("Containers",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
            row.getCompound("Load").getCompound("Content").getCompound("Data").putInt("Version",2);
            var oldLoad=row.getCompound("Load").copy();
            var isolated=CargoContainerSavedData.load(raw,level.registryAccess()).get(updated.containerId());
            helper.assertTrue(isolated.load().isQuarantined() && !isolated.load().isEmpty(),"Old load silently became empty or entered old engine");
            var resaved=new CargoContainerSavedData(); resaved.put(isolated);
            helper.assertTrue(resaved.save(new CompoundTag(),level.registryAccess()).getList("Containers",10).getCompound(0).getCompound("Load").equals(oldLoad),"Quarantine lost original content");
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="numeric_transport")
    public static void liquidLossKeepsNativeRemainderAndReloadedCapabilityFreeze(GameTestHelper helper) {
        var level=helper.getLevel(); var p=helper.absolutePos(new BlockPos(6,2,6));
        // A liquid-tight chamber blocks exterior water, so use light exposure for mB loss.
        level.setBlockAndUpdate(p,Blocks.SEA_LANTERN.defaultBlockState());
        var asset=empty(helper,true,p);
        var rules=FluidPropertyDefinition.fromJson(id("minecraft:liquid/water"),JsonParser.parseString("""
            {"schema_version":2,"form":"liquid","mass_per_bucket":1,"decal":"cargoverse:decal_none",
             "transport":{"light_exposure":{"max":0,"loss":{"grace_ticks":0,"interval_ticks":1,"amount":100}}}}
            """).getAsJsonObject()).snapshot();
        var identity=FluidCargoIdentity.capture(new FluidStack(Fluids.WATER,2300),level.registryAccess());
        var initial=load(helper,asset,FluidCargoLoad.load(identity,2300,rules,asset.container(),level.getGameTime()),true);
        helper.runAfterDelay(5,()-> {
            var result=CargoTransportService.environment(level,initial);
            helper.assertTrue(result.load().units()==1800 && Math.abs(result.load().cargoMass()-1.8)<1e-9,"Fluid damage rounded to buckets or used pcs");
            var content=(FluidCargoLoad)result.load().content();
            var incoming=content.append(1000,rules,asset.container(),level.getGameTime());
            helper.assertTrue(incoming.amount()==2800 && incoming.session().equals(content.session()),"Liquid replenishment reset state");
            helper.assertTrue(CargoLoadMutation.remove(result.load(),1000).units()==800,"Withdrawal dropped tail mB");
            var restored=CargoContentCodec.decode(CargoContentCodec.encode(content),level.registryAccess());
            helper.assertTrue(restored.amount()==1800 && restored.session().rules().capabilities().sealingLevel()==1,"Fluid session/capabilities were not frozen");
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=65,batch="numeric_transport_scheduler")
    public static void schedulerCommitsToTheExistingAuthorityAndUnavailablePathsPause(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level);
        var p=helper.absolutePos(new BlockPos(6,2,6)); level.setBlockAndUpdate(p.west(),Blocks.WATER.defaultBlockState());
        var asset=empty(helper,false,p);
        var rules=itemRules("{\"water_exposure\":{\"loss\":{\"grace_ticks\":0,\"interval_ticks\":1,\"amount\":1}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        repo.save(load(helper,asset,ItemCargoLoad.load(new ItemCargoPayload(identity,100),rules,asset.container(),level.getGameTime()),false));
        helper.runAfterDelay(42,()-> {
            var updated=repo.findById(asset.containerId());
            helper.assertTrue(updated.load().units()<100 && updated.load().units()>0,"Runtime scheduler did not commit numerical damage");
            int count=updated.load().units();
            helper.assertTrue(repo.findById(asset.containerId()).load().units()==count,"Repeated read applied numerical damage twice");
            var far=new CargoPhysicalState(level.dimension().location().toString(),"","",0,"test:box",new BlockPos(29_000_000,100,29_000_000),1,1,1,1);
            repo.save(updated.withPhysical(far));
            var unknown=repo.findById(asset.containerId());
            helper.assertTrue(unknown.load().units()==count && unknown.load().content().session().state().previous()==null,"Unavailable path billed an offline window");
            helper.assertTrue(!level.getChunkSource().hasChunk(far.origin().getX()>>4,far.origin().getZ()>>4),"Runtime sampler loaded a chunk");
            repo.save(unknown.withLoad(CargoLoad.EMPTY));
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=30,batch="numeric_transport")
    public static void missingInitialTemperatureFailsWithoutCreatingAValidLoad(GameTestHelper helper) {
        var asset=empty(helper,false,new BlockPos(29_000_000,100,29_000_000));
        var rules=itemRules("{\"aging\":{\"budget_ticks\":100,\"temperature_rates\":{\"breakpoints\":[],\"rates\":[1]},\"loss\":{\"interval_ticks\":20,\"amount\":1}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),helper.getLevel().registryAccess());
        boolean rejected=false;
        try { load(helper,asset,ItemCargoLoad.load(new ItemCargoPayload(identity,20),rules,asset.container(),0),false); }
        catch(IllegalArgumentException expected) { rejected=true; }
        helper.assertTrue(rejected && !asset.hasCargo(),"Unknown initial temperature became a valid transport batch");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=30,batch="numeric_transport")
    public static void operatingSettingsAreFrozenAndSurviveEmptyingWithoutResettingTemperature(GameTestHelper helper) {
        var level=helper.getLevel(); var asset=empty(helper,false,helper.absolutePos(new BlockPos(6,2,6)));
        var d=definition(false);
        var caps=new TransportCapabilities(0,0,0,0,1,0,0);
        var control=new TransportCapabilities.ThermalControl(Set.of(TransportCapabilities.Mode.COOLING),-10,60,
            new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF,20));
        var equipped=new CargoContainerDefinition(d.id(),d.schemaVersion(),d.template(),d.manufacturer(),d.displayName(),d.description(),d.sizeClass(),
            d.tradeCurrency(),d.dispatchPoints(),d.capacity(),d.emptyMass(),d.allowedCargoClasses(),d.cargoClassCapacityModifiers(),
            d.specialDesigns(),d.designDefects(),d.tags(),caps,control);
        var rules=itemRules("{\"temperature\":{\"min\":0,\"max\":100,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        var draft=ItemCargoLoad.load(new ItemCargoPayload(identity,10),rules,asset.container(),0);
        var prepared=CargoTransportService.prepare(level,asset,draft,equipped);
        var loaded=asset.withLoad(new CargoLoad(prepared,new CompoundTag(),10,"active","",0));
        var settings=new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING,25);
        var changed=loaded.withThermalSettings(settings);
        helper.assertTrue(changed.load().content().session().state().equals(loaded.load().content().session().state()),"Changing target reset temperature or age");
        boolean rejected=false;
        try { changed.withThermalSettings(new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING,70)); }
        catch(IllegalArgumentException expected) { rejected=true; }
        helper.assertTrue(rejected,"Out-of-range target bypassed frozen support");
        var emptied=changed.withLoad(CargoLoadMutation.remove(changed.load(),10));
        helper.assertTrue(!emptied.hasCargo() && settings.equals(emptied.thermalSettings()),"Emptying erased retained work settings");
        var ledger=new CargoContainerSavedData(); ledger.put(emptied);
        var restored=CargoContainerSavedData.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess()).get(emptied.containerId());
        helper.assertTrue(settings.equals(restored.thermalSettings()),"Empty work settings did not survive save/reload");
        var afterReload=CargoTransportService.prepare(level,restored,draft,definition(false));
        helper.assertTrue(afterReload.session().settings().mode()==TransportCapabilities.Mode.OFF,"Removed thermal support activated an incompatible retained setting");
        var changedCaps=new CargoContainerDefinition(d.id(),d.schemaVersion(),d.template(),d.manufacturer(),d.displayName(),d.description(),d.sizeClass(),
            d.tradeCurrency(),d.dispatchPoints(),d.capacity(),d.emptyMass(),d.allowedCargoClasses(),d.cargoClassCapacityModifiers(),
            d.specialDesigns(),d.designDefects(),d.tags(),new TransportCapabilities(1,0,0,0,1,0,0),control);
        helper.assertTrue(!CargoTransportService.compatible(changed,changedCaps,rules.properties()),"Reload changed capabilities without rejecting append");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="numeric_transport_native")
    public static void sableTemplateCenterUsesFullPoseInsteadOfStorageCoordinates(GameTestHelper helper) {
        var level=helper.getLevel(); var p=helper.absolutePos(new BlockPos(6,3,6));
        var positions=List.of(p,p.east(),p.east(2),p.east(2).south());
        for(var b:positions) level.setBlockAndUpdate(b,Blocks.STONE.defaultBlockState());
        var body=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,p,positions,dev.ryanhcode.sable.companion.math.BoundingBox3i.from(positions));
        helper.assertTrue(body!=null,"Native fixture failed to assemble");
        var physical=new CargoPhysicalState(level.dimension().location().toString(),"sable",body.getUniqueId().toString(),body.getRuntimeId(),"test:box",p,3,1,2,4);
        helper.runAfterDelay(5,()-> {
            var sample=TransportWorldSampler.sample(level,physical);
            helper.assertTrue(sample!=null,"Loaded Sable frame was unavailable");
            var expected=body.logicalPose().transformPosition(new org.joml.Vector3d(body.getPlot().getCenterBlock().getX()+1.5,
                body.getPlot().getCenterBlock().getY()+.5,body.getPlot().getCenterBlock().getZ()+1));
            helper.assertTrue(sample.point().distance(expected)<1e-6 && Math.abs(sample.point().x-p.getX())<5 && Math.abs(sample.point().z-p.getZ())<5,
                "Transport sampled native storage coordinates or confused center and COM");
            level.setBlockAndUpdate(body.getPlot().getCenterBlock().east(3),Blocks.STONE.defaultBlockState());
            helper.runAfterDelay(3,()-> {
                var changed=TransportWorldSampler.sample(level,physical);
                helper.assertTrue(changed!=null && changed.key().equals(sample.key()) && !changed.motionKey().equals(sample.motionKey()),
                    "Mass change erased environment continuity or retained an invalid point-velocity baseline");
                helper.succeed();
            });
        });
    }
}
