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
            Set.of(liquid?CargoClass.LIQUID:CargoClass.SOLID),Map.of(),Set.of(),List.of(),Set.of(),
            liquid ? TransportConfiguration.abilities(JsonParser.parseString(
                "{\"cargoverse:sealing\":{\"level\":1}}"), "test:liquid").compile().capabilities()
                : TransportCapabilities.NONE,null);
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
        // These runtime/recovery probes use frozen numerical envelopes, not live datapack syntax.
        return ItemTransportProfile.fromSnapshot(id("minecraft:solid/iron_ingot"),properties(transport)).snapshot();
    }
    private static com.google.gson.JsonObject properties(String transport) {
        var json=JsonParser.parseString("""
            {"schema_version":3,"cargo_class":"solid","unit_mass":0.1,"decal":"cargoverse:decal_none","admission_policy":"standard","transport_requirements":[]}
            """).getAsJsonObject(); json.add("transport",JsonParser.parseString(transport)); return json;
    }
    private static CargoContainerInstance load(GameTestHelper helper,CargoContainerInstance asset,CargoContent draft,boolean liquid) {
        var content=CargoTransportService.prepare(helper.getLevel(),asset,draft,definition(liquid));
        return asset.withLoad(new CargoLoad(content,new CompoundTag(),100,"active","",0));
    }

    private static CargoContainerInstance fragile(GameTestHelper helper) {
        var asset=empty(helper,false,helper.absolutePos(new BlockPos(6,2,6)));
        var rules=itemRules("{\"impact\":{\"max_velocity_change\":10,\"damage_amount\":1}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),helper.getLevel().registryAccess());
        return load(helper,asset,ItemCargoLoad.load(new ItemCargoPayload(identity,10),rules,asset.container(),0),false);
    }
    private static CargoInspectionView inspectionView(net.minecraft.server.level.ServerLevel level,CargoContainerInstance asset) {
        var viewer=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(asset.ownerId(),"PdaTest"));
        return CargoInspectionProjection.create(level,viewer,asset);
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="endpoint_motion_cache")
    public static void safeMotionUsesRuntimeMemoryAndInspectionDoesNotCommitOrResample(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level); var asset=fragile(helper);
        repo.save(asset);
        helper.assertTrue(!CargoTransportService.needsEnvironmentUpdates(asset),"Pure fragile cargo still scheduled full environment work");
        helper.assertTrue(CargoTransportService.environment(level,asset)==asset,"Pure fragile cargo generated an environment proposal");
        helper.assertTrue(CargoTransportService.impact(level,asset)==asset,"Baseline sampling rewrote the cargo ledger");
        var cached=CargoTransportMotionCache.peek(level,asset); int count=cached.sampler.sampleCount();
        long firstTick=cached.sampler.tick();
        helper.assertTrue(CargoTransportService.impact(level,asset)==asset && count==cached.sampler.sampleCount(),"Repeated tick resampled or rewrote the ledger");
        var noTilt=TransportWorldSampler.sample(level,asset.physical(),false);
        helper.assertTrue(noTilt.gravity()==null && noTilt.supportTiltDegrees()==null,"Motion-only read still fetched gravity/tilt");
        helper.assertTrue(noTilt==TransportWorldSampler.sample(level,asset.physical(),false),"Same tick did not reuse the reference-point sample");
        helper.runAfterDelay(9,()-> {
            helper.assertTrue(CargoTransportService.beforeTransfer(level,asset)==asset,"Early transfer query changed the ledger");
            helper.assertTrue(cached.sampler.tick()==firstTick && cached.sampler.sampleCount()==1,
                "An intervening tick or transfer request created an extra velocity sample");
        });
        helper.runAfterDelay(10,()-> {
            helper.assertTrue(CargoTransportService.impact(level,asset)==asset,"Safe endpoint wrote the ledger");
            helper.assertTrue(cached.sampler.tick()==firstTick+10 && cached.sampler.known() && cached.sampler.sampleCount()==2,
                "The second endpoint did not become a valid ten-tick comparison");
            var current=CargoContainerSavedData.get(level).get(asset.containerId());
            helper.assertTrue(current==asset,"Safe endpoint sampling published full cargo records");
            var entry=CargoTransportMotionCache.peek(level,current); int before=entry.sampler.sampleCount();
            var view=inspectionView(level,current);
            helper.assertTrue(view.readings().stream().anyMatch(row->row.gauge().kind()==CargoInspectionGauge.Kind.IMPACT
                && row.gauge().current()==null),"Inspection showed a damaging hit after safe samples");
            inspectionView(level,current);
            helper.assertTrue(CargoContainerSavedData.get(level).get(asset.containerId())==current && entry.sampler.sampleCount()==before,
                "HUD mutated authoritative cargo or sampled the world again");
            repo.save(current.withLoad(CargoLoad.EMPTY));
            helper.assertTrue(CargoTransportMotionCache.peek(level,current)==null,"Emptying retained the runtime samples");
            helper.succeed();
        });
    }
    @GameTest(templateNamespace="cargoverse_inspection",template="rail_empty",timeoutTicks=30,batch="inspection_history")
    public static void damagingImpactCommitsAndAppendResetsOnlyItsDisplayCounter(GameTestHelper helper) {
        var level=helper.getLevel();var repo=CargoInstanceRepository.get(level);var original=fragile(helper);
        long tick=level.getServer().overworld().getGameTime();
        var frame=TransportWorldSampler.sample(level,original.physical(),false);
        var cache=CargoTransportMotionCache.get(level,original);
        cache.sampler.sample(tick-10,tick-10,frame.motionKey(),12,0,0);
        var committed=CargoTransportService.impact(level,original);repo.save(committed);
        helper.assertTrue(committed.lastDamagingImpactSpeed()==12 && original.lastDamagingImpactSpeed()==0,"Impact history mutated its source or was not proposed");
        helper.assertTrue(repo.peekAt(original.physical().origin()).lastDamagingImpactSpeed()==12,"Damaging impact history was not committed");
        var content=(ItemCargoLoad)committed.load().content();
        var extra=new ItemCargoLoad(new ItemCargoPayload(content.identity(),content.amount()+1),content.transport(),content.session());
        var appended=committed.withLoad(new CargoLoad(extra,committed.load().affixState(),committed.load().acquisitionCost()+1,"active","",0));repo.save(appended);
        helper.assertTrue(appended.lastDamagingImpactSpeed()==0 && appended.transportLoss()==0,"Appending did not reset the display counters");
        var sameTick=CargoTransportService.impact(level,appended);
        helper.assertTrue(sameTick==appended,"Old motion was replayed as a post-loading damaging hit");
        helper.assertTrue(appended.load().content().session().state().impactSettled(),"Resetting display history reset the damage ledger");
        repo.save(appended.withLoad(CargoLoad.EMPTY));helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="endpoint_motion_cache")
    public static void uncommittedHitRemainsReplayableAndCommittedHitBillsOnlyOnce(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level); var asset=fragile(helper);
        long tick=level.getServer().overworld().getGameTime();
        var frame=TransportWorldSampler.sample(level,asset.physical(),false);
        var entry=CargoTransportMotionCache.get(level,asset);
        entry.sampler.sample(tick-10,tick-10,frame.motionKey(),12,0,0);
        var proposal=CargoTransportService.impact(level,asset);
        helper.assertTrue(asset.load().units()==10 && proposal.load().units()==9,"Motion proposal mutated its source or missed the hit");
        helper.assertTrue(asset.lastDamagingImpactSpeed()==0 && proposal.lastDamagingImpactSpeed()==12,
            "The loss proposal did not carry the impact reading atomically");
        var retry=CargoTransportService.impact(level,asset);
        helper.assertTrue(retry.load().units()==9 && retry.load().content().session().state().impactSequence()==1,
            "Discarded proposal consumed the event or generated another event ID");
        repo.save(retry);
        helper.assertTrue(CargoTransportService.impact(level,retry)==retry,"Committed hit billed or published twice");
        helper.assertTrue(CargoTransportMotionCache.get(level,retry)==entry,"Committing an event lost the runtime samples");
        entry.publishCheckpoint(); // An uncommitted later checkpoint must not invalidate the accepted source.
        helper.assertTrue(CargoTransportMotionCache.get(level,retry)==entry,"An uncommitted checkpoint displaced the last committed source");
        var paused=retry.withLoad(retry.load().withContent(retry.load().content().withSession(retry.load().content().session().paused())));
        repo.save(paused);
        helper.assertTrue(CargoTransportMotionCache.peek(level,paused)==null,"Explicit pause retained live samples");
        var resumed=CargoTransportService.impact(level,paused);
        helper.assertTrue(resumed==paused && !CargoTransportMotionCache.peek(level,paused).sampler.armed(),"Resume billed a jump or immediately rearmed");
        repo.save(paused.withLoad(CargoLoad.EMPTY)); helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="endpoint_motion_cache")
    public static void environmentCommitKeepsMotionButPhysicalRebindingInvalidatesIt(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level);
        var empty=empty(helper,false,helper.absolutePos(new BlockPos(6,2,6)));
        var rules=itemRules("{\"impact\":{\"max_velocity_change\":10,\"damage_amount\":1},\"temperature\":{\"min\":-1000,\"max\":1000,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        var asset=load(helper,empty,ItemCargoLoad.load(new ItemCargoPayload(identity,10),rules,empty.container(),0),false);
        repo.save(asset); CargoTransportService.impact(level,asset);
        var initial=CargoTransportMotionCache.peek(level,asset);
        helper.runAfterDelay(3,()-> {
            var current=CargoContainerSavedData.get(level).get(asset.containerId());
            var updated=CargoTransportService.environment(level,current); repo.save(updated);
            helper.assertTrue(CargoTransportMotionCache.peek(level,updated)==initial,"Environment commit discarded continuous motion samples");
            var view=inspectionView(level,updated);
            helper.assertTrue(view.readings().stream().anyMatch(row->row.key().equals(TransportPresentation.PREFIX+"property.temperature_sensitive")
                && row.gauge().current()!=null && row.gauge().current().equals(updated.load().content().session().state().previous().climate())
                && row.state().equals(TransportPresentation.riskKey(TransportEvaluator.Risk.SAFE))),"Inspection lost the committed environment reading");
            var moved=updated.withPhysical(new CargoPhysicalState(updated.physical().dimensionId(),"","",0,"test:box",
                updated.physical().origin().east(),1,1,1,1));
            repo.save(moved);
            helper.assertTrue(CargoTransportMotionCache.peek(level,moved)==null,"Physical rebind retained the old motion samples");
            repo.save(moved.withLoad(CargoLoad.EMPTY)); helper.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="endpoint_motion_cache")
    public static void runtimeWindowDoesNotLeakAcrossReloadsOrIdenticalNewBatches(GameTestHelper helper) {
        var level=helper.getLevel(); var first=fragile(helper);
        CargoTransportService.impact(level,first); var old=CargoTransportMotionCache.peek(level,first);
        var decoded=CargoContentCodec.decode(CargoContentCodec.encode(first.load().content()),level.registryAccess());
        var restored=first.withLoad(first.load().withContent(decoded));
        CargoTransportService.impact(level,restored);
        helper.assertTrue(CargoTransportMotionCache.peek(level,restored)!=old && !CargoTransportMotionCache.peek(level,restored).sampler.armed(),
            "Restored cargo reused old transient history");
        var fresh=load(helper,first.withLoad(CargoLoad.EMPTY),first.load().content(),false);
        CargoTransportService.impact(level,fresh);
        helper.assertTrue(CargoTransportMotionCache.peek(level,fresh).sampler.sampleCount()==1
            && CargoTransportMotionCache.peek(level,fresh).sampler.armed(),"Identical new batch inherited another batch's event state");
        CargoTransportService.forgetMotion(level,fresh.containerId()); helper.succeed();
    }

    @SuppressWarnings("deprecation")
    @GameTest(template="rail_empty",timeoutTicks=30,batch="numeric_transport")
    public static void archiveUsesFrozenCapabilitiesAndKeepsNativeUnitsAcrossTheWire(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level);
        var asset=empty(helper,false,helper.absolutePos(new BlockPos(6,2,6)));
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(asset.ownerId(),"CV_Archive"));
        var d=definition(false);
        var caps=new TransportCapabilities(2,1,3,2,0,3);
        var equipped=new CargoContainerDefinition(d.id(),d.schemaVersion(),d.template(),d.manufacturer(),d.displayName(),d.description(),d.sizeClass(),
            d.tradeCurrency(),d.dispatchPoints(),d.capacity(),d.emptyMass(),d.allowedCargoClasses(),d.cargoClassCapacityModifiers(),
            d.specialDesigns(),d.designDefects(),d.tags(),caps,null);
        var rules=itemRules("{\"impact\":{\"max_velocity_change\":10,\"damage_amount\":1}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        var draft=ItemCargoLoad.load(new ItemCargoPayload(identity,10),rules,asset.container(),0);
        var loaded=asset.withLoad(new CargoLoad(CargoTransportService.prepare(level,asset,draft,equipped),new CompoundTag(),0,"active","",0)).withPhysical(null);
        repo.save(loaded);
        var emptyLiquid=empty(helper,true,BlockPos.ZERO).withPhysical(null);
        // Same owner, no live cargo key: medium and native capacity must come from the equipment.
        emptyLiquid=new CargoContainerInstance(emptyLiquid.containerId(),asset.ownerId(),"archive_liquid",emptyLiquid.containerDefinitionId(),
            emptyLiquid.container(),CargoLoad.EMPTY,null,"active","",0,0,BlockPos.ZERO);
        repo.save(emptyLiquid);
        try {
            var profile=cn.or15.cargoverse.player.PlayerShippingProfileViewService.create(level,player);
            var row=profile.cargoContainers().stream().filter(value->value.containerId()==asset.containerId()).findFirst().orElseThrow();
            helper.assertTrue(row.protectionLevels().equals(TransportLabels.capabilities(caps,true)),"Archive used current/missing definition instead of frozen capabilities");
            helper.assertTrue(row.cargoProperties().equals(List.of("cargoverse:transport/property/fragile")),"Protection erased intrinsic cargo properties");
            final long liquidId=emptyLiquid.containerId();
            var liquidRow=profile.cargoContainers().stream().filter(value->value.containerId()==liquidId).findFirst().orElseThrow();
            helper.assertTrue(liquidRow.capacity()==100000 && liquidRow.cargoUnit().equals("mB"),"Empty liquid archive used bucket capacity or item units");
            var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),level.registryAccess());
            try {
                var codec=cn.or15.cargoverse.network.OpenPlayerShippingProfilePacket.STREAM_CODEC;
                codec.encode(buf,new cn.or15.cargoverse.network.OpenPlayerShippingProfilePacket(profile));
                var decoded=codec.decode(buf).profile();
                helper.assertTrue(decoded.cargoContainers().equals(profile.cargoContainers()) && buf.readableBytes()==0,"Archive numeric labels changed in network round trip");
            } finally { buf.release(); }
        } finally {
            repo.save(loaded.withLoad(CargoLoad.EMPTY).withStatus("invalid","test_completed"));
            repo.save(emptyLiquid.withStatus("invalid","test_completed"));
        }
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="numeric_transport")
    public static void nativeItemLossIsOnceAndAppendWithdrawalAndReloadKeepState(GameTestHelper helper) {
        var level=helper.getLevel(); var p=helper.absolutePos(new BlockPos(6,2,6));
        level.setBlockAndUpdate(p,Blocks.WATER.defaultBlockState());
        var empty=empty(helper,false,p);
        var rules=itemRules("""
            {"water_exposure":{"loss":{"grace_ticks":0,"interval_ticks":1,"amount":1}},
             "containment":{"required_level":1,"loss":{"grace_ticks":0,"interval_ticks":1,"amount":1}}}
            """);
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),level.registryAccess());
        var initial=load(helper,empty,ItemCargoLoad.load(new ItemCargoPayload(identity,80),rules,empty.container(),level.getGameTime()),false);
        helper.runAfterDelay(5,()-> {
            var updated=CargoTransportService.environment(level,initial);
            helper.assertTrue(updated.load().units()==70,"pcs damage was not native or elapsed observation was repeated");
            var report=updated.load().content().session().report();
            long now=level.getServer().overworld().getGameTime();
            var water=report.current(TransportState.Factor.WATER,now);
            var containment=report.current(TransportState.Factor.CONTAINMENT,now);
            helper.assertTrue(water!=null && water.risk()==TransportEvaluator.Risk.LOSS && water.lostAmount()==5
                && containment!=null && containment.risk()==TransportEvaluator.Risk.LOSS && containment.lostAmount()==5,
                "Both violated conditions must deduct cargo and retain separate reports");
            var view=inspectionView(level,updated);
            helper.assertTrue(view.loss()==10 && view.quantity().equals("70 pcs"),
                "PDA lost native loss units or used old affix metadata");
            helper.assertTrue(view.readings().size()==2 && view.readings().stream().allMatch(row->
                row.state().equals(TransportPresentation.riskKey(TransportEvaluator.Risk.EXPOSED))),
                "Inspection showed a live loss event instead of the current unmet condition");
            helper.assertTrue(view.readings().stream().anyMatch(row->row.gauge().kind()==CargoInspectionGauge.Kind.HUMIDITY
                && Boolean.FALSE.equals(row.gauge().compliant()) && row.value().isEmpty()),
                "Immersion did not move the pointer outside its range or exposed a fake numeric reading");
            helper.assertTrue(CargoTransportService.environment(level,updated).equals(updated),"Same tick applied loss twice");
            var current=(ItemCargoLoad)updated.load().content();
            var appended=current.append(new ItemCargoPayload(identity,5),rules,updated.container(),level.getGameTime()).load().orElseThrow();
            var prepared=CargoTransportService.prepare(level,updated,appended,definition(false));
            helper.assertTrue(prepared.amount()==75 && prepared.session().equals(current.session()),"Append refreshed numerical state");
            var partial=CargoLoadMutation.remove(updated.load(),5);
            helper.assertTrue(partial.content().session().equals(current.session()),"Partial withdrawal reset session");
            var restored=CargoContentCodec.decode(CargoContentCodec.encode(current),level.registryAccess());
            helper.assertTrue(restored.amount()==70 && restored.session().equals(current.session().paused()),"Restore did not pause without resetting state");
            helper.assertTrue(restored.session().report().equals(TransportReport.EMPTY),"Restart restored a stale safe/damage report");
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
        var rules=new FluidTransportSnapshot(ItemTransportProfile.fromSnapshot(id("minecraft:liquid/water"),JsonParser.parseString("""
            {"schema_version":3,"cargo_class":"liquid","unit_mass":1,"decal":"cargoverse:decal_none","admission_policy":"standard","transport_requirements":[],
             "transport":{"light_exposure":{"max":0,"loss":{"grace_ticks":0,"interval_ticks":1,"amount":100}}}}
            """).getAsJsonObject()).snapshot());
        var identity=FluidCargoIdentity.capture(new FluidStack(Fluids.WATER,2300),level.registryAccess());
        var initial=load(helper,asset,FluidCargoLoad.load(identity,2300,rules,asset.container(),level.getGameTime()),true);
        helper.assertTrue(new CargoInspectionView.RemainingSpace(CargoKind.LIQUID,100_000)
            .equals(inspectionView(level,asset).remainingSpace()),"Empty liquid PDA did not show the capacity in mB");
        helper.runAfterDelay(5,()-> {
            var result=CargoTransportService.environment(level,initial);
            helper.assertTrue(result.load().units()==1800 && Math.abs(result.load().cargoMass()-1.8)<1e-9,"Fluid damage rounded to buckets or used pcs");
            helper.assertTrue(new CargoInspectionView.RemainingSpace(CargoKind.LIQUID,98_200)
                .equals(inspectionView(level,result).remainingSpace()),"Liquid PDA rounded the available volume");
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
        var p=helper.absolutePos(new BlockPos(6,2,6)); level.setBlockAndUpdate(p,Blocks.WATER.defaultBlockState());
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
    public static void unavailableEnvironmentPausesShippingTimeWithoutBlockingLoad(GameTestHelper helper) {
        var asset=empty(helper,false,new BlockPos(29_000_000,100,29_000_000));
        var rules=itemRules("{\"aging\":{\"budget_ticks\":100,\"temperature_rates\":{\"breakpoints\":[],\"rates\":[1]},\"loss\":{\"interval_ticks\":20,\"amount\":1}}}");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),helper.getLevel().registryAccess());
        var loaded=load(helper,asset,ItemCargoLoad.load(new ItemCargoPayload(identity,20),rules,asset.container(),0),false);
        var updated=CargoTransportService.environment(helper.getLevel(),loaded);
        helper.assertTrue(updated.load().units()==20 && updated.load().content().session().state().effectiveAgeTicks()==0,
            "Unavailable carrier advanced the transport allowance");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=30,batch="numeric_transport")
    public static void operatingSettingsAreFrozenAndSurviveEmptyingWithoutResettingTemperature(GameTestHelper helper) {
        var level=helper.getLevel(); var asset=empty(helper,false,helper.absolutePos(new BlockPos(6,2,6)));
        var d=definition(false);
        var caps=new TransportCapabilities(0,0,0,0,1,0);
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
            d.specialDesigns(),d.designDefects(),d.tags(),new TransportCapabilities(1,0,0,0,1,0),control);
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
            var rebound=new CargoPhysicalState(physical.dimensionId(),physical.physicsProvider(),physical.physicsId(),
                physical.physicsRuntimeId(),physical.templateId(),physical.origin(),4,1,2,4);
            var shifted=TransportWorldSampler.sample(level,rebound);
            helper.assertTrue(shifted!=null && !shifted.motionKey().equals(sample.motionKey()),
                "Changing the reference point retained a cached point-velocity baseline");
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
