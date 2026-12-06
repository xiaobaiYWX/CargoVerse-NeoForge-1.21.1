package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition;
import cn.or15.cargoverse.physics.*;
import cn.or15.cargoverse.registry.ModBlocks;
import com.google.gson.JsonParser;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import java.util.*;

@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class CargoComponentGameTests {
    private CargoComponentGameTests() {}
    private static CargoContainerSnapshot equipment() {
        return new CargoContainerSnapshot("Test","","test:missing_template","test:maker","S",1,1000,100.3,List.of("solid"),List.of(),"",0);
    }
    private static CargoLoad load(GameTestHelper helper,int amount) {
        var json=JsonParser.parseString("""
            {"schema_version":3,"form":"solid","mass_per_item":0.1,"admission_policy":"standard","decal":"cargoverse:decal_food",
             "transport_conditions":{
              "cargoverse:cold_sensitive":{"min_temperature":0,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
              "cargoverse:heat_sensitive":{"max_temperature":30,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
              "cargoverse:fragile":{"max_velocity_change":10,"damage_amount":1}}}
            """).getAsJsonObject();
        var rules=ItemPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/apple"),json).snapshot().withStackSize(1);
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.APPLE),helper.getLevel().registryAccess());
        return new CargoLoad(ItemCargoLoad.load(new ItemCargoPayload(identity,amount),rules,equipment(),0),new CompoundTag(),0,"active","",0);
    }
    private static CargoContainerInstance asset(GameTestHelper helper,long id,CargoPhysicalState physical) {
        return new CargoContainerInstance(id,UUID.randomUUID(),"test","test:box",equipment(),CargoLoad.EMPTY,physical,"active","",0,0,BlockPos.ZERO);
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="cargo_components_spawn")
    public static void actualContainerAssemblyPreservesBindingsPastMovementChecks(GameTestHelper helper) {
        var level=helper.getLevel(); var repo=CargoInstanceRepository.get(level);
        var offer=cn.or15.cargoverse.trade.CargoContainerOfferService.resolve("cargoverse:aui/atlas_sd_s").orElseThrow();
        long id=repo.allocateId(); var initial=asset(helper,id,null); repo.save(initial);
        var template = level.getStructureManager().get(offer.container().template()).orElseThrow();
        // The five-block-high G2 template must remain below the small scene barrier roof.
        var centre = helper.absolutePos(new BlockPos(4,1,4));
        var area = cn.or15.cargoverse.ship.CargoSpawnAreaValidator.validateTemplate(level,centre,template.getSize());
        helper.assertTrue(area.clear(),"Spawn fixture obstructed: "+area.status()+" at "+area.obstructionPosition()+" / "+area.obstructionName().getString());
        var spawn=cn.or15.cargoverse.ship.CargoContainerSpawner.spawn(level,offer,initial,centre);
        helper.assertTrue(spawn.success(),"Actual container spawn failed: "+spawn.message());
        helper.runAtTickTime(5,()-> {
            var stored=CargoContainerSavedData.get(level).get(id); var physical=stored.physical();
            helper.assertTrue(physical!=null && physical.layout().captured() && !physical.layout().massAnchors().isEmpty(),"Assembly did not persist its component layout");
            var access=CargoPhysicsAdapters.current().blockAccess(level,physical).orElseThrow();
            for(var slot:physical.layout().displays()) {
                var position=access.templateOrigin().offset(slot.position());
                helper.assertTrue(access.level().getBlockState(position).is(slot.condition()?ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get():ModBlocks.CARGO_ARTWORK_DISPLAY_ANCHOR.get()),
                    "Initial generation left a template marker in the assembled container");
                var anchor=(CargoDecalAnchorBlockEntity)access.level().getBlockEntity(position);
                helper.assertTrue(anchor!=null && anchor.containerId()==id,"Movement validation lost a newly assembled display binding");
            }
            for(var pos:physical.layout().massAnchors())
                helper.assertTrue(((CargoMassPlaceholderBlockEntity)access.level().getBlockEntity(access.templateOrigin().offset(pos))).containerId()==id,"Movement validation lost a mass binding");
            var loaded=stored.withLoad(load(helper,3)); repo.save(loaded); CargoPhysicalRefreshService.refreshOrQueue(level,stored);
            var current=CargoContainerSavedData.get(level).get(id);
            helper.assertTrue(CargoPhysicalAppearanceService.refresh(level,current).updated()==0,"A stale refresh request overwrote the current cargo pictures");
            helper.assertTrue(CargoPhysicsAdapters.current().removeContainer(level,id,physical),"Test body cleanup failed");
            CargoContainerSavedData.get(level).remove(id); helper.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="cargo_components_static")
    public static void deletedAssetCannotRefreshFromAStaleSnapshot(GameTestHelper helper) {
        var level=helper.getLevel();
        var origin=helper.absolutePos(new BlockPos(1,1,1));
        level.setBlock(origin,ModBlocks.CARGO_MASS_PLACEHOLDER.get().defaultBlockState(),Block.UPDATE_ALL);
        var anchor=(CargoMassPlaceholderBlockEntity)level.getBlockEntity(origin);
        var repo=CargoInstanceRepository.get(level);
        long id=repo.allocateId();
        anchor.bind(id);
        var layout=CargoPhysicalLayout.capture(level,origin,List.of(origin));
        var physical=new CargoPhysicalState(level.dimension().location().toString(),"","",0,
            "test:missing_template",origin,1,1,1,1,layout);
        var stale=asset(helper,id,physical);
        repo.save(stale);
        CargoPhysicalRefreshService.scheduleAfterTransaction(level,stale);
        repo.remove(id);
        anchor.setAssignedMass(7);
        CargoPhysicalRefreshService.refreshOrQueue(level,stale);
        helper.assertTrue(repo.peekById(id)==null,"Derived refresh resurrected a deleted asset");
        helper.assertTrue(anchor.getAssignedMass()==7,"A stale snapshot overwrote an orphaned mass anchor");
        helper.assertTrue(repo.pollPendingPhysicalRefreshes(100).stream().noneMatch(value->value==id),
            "A stale refresh rescheduled a deleted asset");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=30,batch="cargo_components_static")
    public static void emptyLoadUnloadAndReplacementKeepAuthoredAnchors(GameTestHelper helper) {
        var level=helper.getLevel(); var origin=helper.absolutePos(new BlockPos(1,1,1));
        var cargo=origin; var warning=origin.east(); var unused=origin.east(2);
        level.setBlock(cargo,ModBlocks.CARGO_CLASS_DECAL_MARKER.get().defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(warning,ModBlocks.AFFIX_DECAL_MARKER.get().defaultBlockState().setValue(StaticDecalBlock.FACING,Direction.WEST)
            .setValue(StaticDecalBlock.SIZE,StaticDecalBlock.DecalSize.TWO),Block.UPDATE_ALL);
        level.setBlock(unused,ModBlocks.AFFIX_DECAL_MARKER.get().defaultBlockState().setValue(AffixDecalMarkerBlock.SLOT,4),Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockEntity(warning)==null && CargoPhysicalLayout.capture(level,origin,List.of(cargo,warning,unused)).displays().isEmpty(),
            "Template editors were treated as bound runtime displays");
        CargoPhysicalComponents.createRuntimeDisplays(level,origin,List.of(cargo,warning,unused));
        helper.assertTrue(level.getBlockState(warning).is(ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get())
            && level.getBlockState(warning).getValue(StaticDecalBlock.FACING)==Direction.WEST
            && level.getBlockState(warning).getValue(StaticDecalBlock.SIZE)==StaticDecalBlock.DecalSize.TWO
            && level.getBlockState(unused).getValue(AffixDecalMarkerBlock.SLOT)==4,"Conversion lost the authored layout");
        var layout=CargoPhysicalLayout.capture(level,origin,List.of(cargo,warning,unused));
        long id=CargoInstanceRepository.get(level).allocateId();
        for(var p:List.of(cargo,warning,unused)) ((CargoDecalAnchorBlockEntity)level.getBlockEntity(p)).bind(id);
        var physical=new CargoPhysicalState(level.dimension().location().toString(),"","",0,"test:missing_template",origin,3,1,1,3,layout);
        var asset=asset(helper,id,physical); var anchor=(CargoDecalAnchorBlockEntity)level.getBlockEntity(warning);
        var empty=CargoPhysicalAppearanceService.refresh(level,asset);
        helper.assertTrue(!empty.retry() && anchor.artwork()==null && level.getBlockEntity(unused)!=null,"Empty slots disappeared or needed the original template");
        CargoPhysicalComponents.createRuntimeDisplays(level,origin,List.of(cargo,warning,unused));
        helper.assertTrue(level.getBlockEntity(warning)==anchor && anchor.containerId()==id,"Repeated generation conversion reset a runtime anchor");
        var loaded=asset.withLoad(load(helper,3));
        CargoPhysicalAppearanceService.refresh(level,loaded);
        helper.assertTrue(level.getBlockEntity(warning)==anchor && anchor.artwork().equals(ResourceLocation.parse("cargoverse:decal_warning_cold_sensitive")),"Loading replaced the anchor or used merged temperature text");
        helper.assertTrue(anchor.getModelData().get(CargoDecalAnchorBlockEntity.DISPLAY).is(ModBlocks.DECALS.get("warning_cold_sensitive").get()),"Mesh data lost the condition picture");
        var preview=cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot.read(level,loaded);
        helper.assertTrue(preview.blocks().stream().anyMatch(b->Block.stateById(b.stateId()).is(ModBlocks.DECALS.get("warning_cold_sensitive").get())),
            "Physical preview required a reloaded template or lost the frozen condition artwork");
        long revision=anchor.revision();
        helper.assertTrue(CargoPhysicalAppearanceService.refresh(level,asset.withLoad(load(helper,2))).updated()==0 && anchor.revision()==revision,"Amount-only changes resent pictures");
        var saved=anchor.saveWithoutMetadata(level.registryAccess());
        var restored=new CargoDecalAnchorBlockEntity(warning,level.getBlockState(warning));
        restored.loadWithComponents(saved,level.registryAccess());
        helper.assertTrue(restored.containerId()==id && restored.artwork().equals(anchor.artwork()) && restored.revision()==revision,"Anchor persistence lost its binding/picture/version");
        CargoPhysicalAppearanceService.refresh(level,asset);
        helper.assertTrue(level.getBlockEntity(warning)==anchor && anchor.artwork()==null
            && level.getBlockState(warning).is(ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get()),"Unloading restored a template marker or removed the anchor");
        level.setBlock(warning,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        var conflict=CargoPhysicalAppearanceService.refresh(level,loaded);
        helper.assertTrue(conflict.conflicts()==1 && level.getBlockState(warning).is(Blocks.STONE),"Refresh overwrote a replacement block");
        level.setBlock(warning,ModBlocks.AFFIX_DECAL_MARKER.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.assertTrue(CargoPhysicalAppearanceService.refresh(level,loaded).conflicts()==1
            && level.getBlockState(warning).is(ModBlocks.AFFIX_DECAL_MARKER.get()),"Refresh converted a newly placed editor marker");
        level.removeBlock(warning,false); CargoPhysicalAppearanceService.refresh(level,loaded);
        helper.assertTrue(level.getBlockState(warning).isAir(),"Refresh recreated a removed component");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="cargo_components_sable")
    public static void sableKeepsEmptyAnchorsAndFractionalMassAcrossRefreshes(GameTestHelper helper) {
        var level=helper.getLevel(); long id=CargoInstanceRepository.get(level).allocateId();
        var massA=BlockPos.ZERO; var massB=new BlockPos(1,0,0); var display=new BlockPos(2,0,0);
        var body=SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(level),
            SableTestHelper.absolutePosition(helper,new Vector3d(4,2,4)),blocks->{
                for(var p:List.of(massA,massB)) {
                    blocks.setBlock(p,ModBlocks.CARGO_MASS_PLACEHOLDER.get().defaultBlockState(),Block.UPDATE_ALL);
                    ((CargoMassPlaceholderBlockEntity)blocks.getBlockEntity(p)).bind(id);
                }
                blocks.setBlock(display,ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get().defaultBlockState(),Block.UPDATE_ALL);
                ((CargoDecalAnchorBlockEntity)blocks.getBlockEntity(display)).bind(id);
                blocks.setBlock(new BlockPos(0,0,1),Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
            });
        helper.runAtTickTime(3,()-> {
            var blocks=body.getPlot().getEmbeddedLevelAccessor();
            var layout=CargoPhysicalLayout.capture(blocks,BlockPos.ZERO,List.of(massA,massB,display,new BlockPos(0,0,1)));
            var physical=new CargoPhysicalState(level.dimension().location().toString(),"sable",body.getUniqueId().toString(),body.getRuntimeId(),"test:missing_template",BlockPos.ZERO,3,1,2,4,layout);
            var empty=asset(helper,id,physical); CargoInstanceRepository.get(level).save(empty);
            var anchor=(CargoDecalAnchorBlockEntity)blocks.getBlockEntity(display);
            helper.assertTrue(anchor!=null && CargoPhysicalComponents.belongsTo(level,anchor,id,false),"Sable dropped or detached the empty display anchor");
            var loaded=empty.withLoad(load(helper,3));
            var mass=CargoPhysicalMassService.refresh(level,loaded);
            helper.assertTrue(!mass.retry() && Math.abs(mass.effectiveMass()-100.6)<0.000001,"Fractional cargo was rounded up per anchor");
            var same=CargoPhysicsAdapters.current().assignMass(level,physical,100.3,0.3).orElseThrow();
            helper.assertTrue(!same.changed(),"Unchanged assignment reset/rebuilt mass anchors");
            helper.assertTrue(Math.abs(body.getMassTracker().getMass()-100.6)<0.000001,"Sable mass tracker kept the old body mass");
            CargoPhysicalAppearanceService.refresh(level,loaded);
            helper.assertTrue(anchor.artwork()!=null && anchor.getModelData().has(CargoDecalAnchorBlockEntity.DISPLAY),"Sable anchor did not receive its display data");
            var unloaded=CargoPhysicalMassService.refresh(level,empty); CargoPhysicalAppearanceService.refresh(level,empty);
            helper.assertTrue(Math.abs(unloaded.effectiveMass()-100.3)<0.000001 && anchor.artwork()==null && blocks.getBlockEntity(display)==anchor,"Emptying lost the display slot or retained cargo mass");
            var detached=(CargoDecalAnchorBlockEntity)blocks.getBlockEntity(display); detached.unbind();
            helper.assertTrue(CargoPhysicalAppearanceService.refresh(level,loaded).conflicts()==1 && detached.artwork()==null,"Refresh adopted an unbound component");
            var tag=CargoContainerInstanceCodec.encode(empty);
            helper.assertTrue(CargoContainerInstanceCodec.decode(tag,level.registryAccess()).physical().layout().equals(layout),"Instance save lost authored layout");
            SableTestHelper.removeSubLevel(SubLevelContainer.getContainer(level),body);
            CargoContainerSavedData.get(level).remove(id);
            helper.succeed();
        });
    }
}
