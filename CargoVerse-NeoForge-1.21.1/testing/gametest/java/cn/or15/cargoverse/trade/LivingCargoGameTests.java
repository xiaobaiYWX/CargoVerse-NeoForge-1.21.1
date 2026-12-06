package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_biological")
@PrefixGameTestTemplate(false)
public final class LivingCargoGameTests {
    @GameTest(template="rail_empty",timeoutTicks=120,batch="living_capacity")
    public static void unloadUsesRemainingSlotsAndRechecksManualAdditionsBeforeCommit(GameTestHelper h) {
        var setup=setup(h);var level=h.getLevel();
        var player=fundedCourier(level,setup.core(),"CapacityOwner");
        var asset=asset(h,player.getUUID());sheep(h,setup,1,false,8);sheep(h,setup,2,false,8);
        h.runAfterDelay(5,()->{
            listSpecies(setup, "sheep");
            var id=new LivingCargoIdentity(ResourceLocation.parse("minecraft:sheep"));
            var capture=LivingCargoService.preview(level,player,context(setup),asset,id,false,2);
            h.assertTrue(capture.allowed()&&capture.amount()==2&&LivingCargoService.commit(level,player,context(setup),capture),"Could not prepare capacity test payload");
            var repo=CargoInstanceRepository.get(level);var loaded=repo.findById(asset.containerId());
            var fillers=new ArrayList<net.minecraft.world.entity.Mob>();
            for(int index=0;index<5;index++) {
                var mob=EntityType.CHICKEN.create(level);mob.setNoAi(true);mob.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(2).south(4)));
                level.addFreshEntity(mob);fillers.add(mob);
            }
            var release=LivingCargoService.preview(level,player,context(setup),loaded,id,true,2);
            h.assertTrue(release.allowed()&&release.amount()==1,"Batch exceeded the one remaining enclosure slot");
            var extra=EntityType.CHICKEN.create(level);extra.setNoAi(true);extra.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(3).south(4)));level.addFreshEntity(extra);
            h.assertTrue(!LivingCargoService.commit(level,player,context(setup),release)&&repo.findById(asset.containerId()).load().units()==2,"Manual additions bypassed commit-time enclosure capacity");
            extra.discard();
            h.assertTrue(LivingCargoService.commit(level,player,context(setup),release),"Freeing the slot did not allow the unchanged release");
            var remaining=repo.findById(asset.containerId());
            var over=EntityType.CHICKEN.create(level);over.setNoAi(true);over.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(3).south(4)));level.addFreshEntity(over);
            var full=LivingCargoService.preview(level,player,context(setup),remaining,id,true,1);
            h.assertTrue(!full.allowed()&&"living_enclosure_full".equals(full.reason())&&remaining.load().units()==1,"Full enclosure accepted another unload");
            h.assertTrue(over.isAlive()&&fillers.stream().allMatch(net.minecraft.world.entity.Mob::isAlive),"Manual overpopulation was removed");h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=120,batch="living_transfer")
    public static void fishReleaseBehindCoreWithoutSearchingForWater(GameTestHelper h) {
        var setup=setup(h);var level=h.getLevel();
        var player=fundedCourier(level,setup.core(),"UnifiedLiving");
        var asset=asset(h,player.getUUID());var fish=EntityType.COD.create(level);fish.setNoAi(true);
        fish.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(2).south(2)));
        level.addFreshEntity(fish);
        h.runAfterDelay(5,()-> {
            listSpecies(setup, "cod");
            var id=new LivingCargoIdentity(ResourceLocation.parse("minecraft:cod"));
            var capture=LivingCargoService.preview(level,player,context(setup),asset,id,false,1);
            h.assertTrue(capture.allowed()&&LivingCargoService.commit(level,player,context(setup),capture),"Common BioPod refused fish: "+capture.reason());
            var loaded=CargoInstanceRepository.get(level).findById(asset.containerId());
            var root=setup.packer().getBlockPos();var firstDrop=root.south(2);
            level.setBlock(root.east(3).south(3),Blocks.WATER.defaultBlockState(),Block.UPDATE_ALL);
            var release=LivingCargoService.preview(level,player,context(setup),loaded,id,true,1);
            h.assertTrue(release.allowed()&&release.amount()==1&&BlockPos.containing(release.releases().getFirst().position()).equals(firstDrop),"Fish did not use the dry drop-off pad behind the core");
            for(int depth=2;depth<=4;depth++)for(int side=-1;side<=1;side++)
                level.setBlock(root.south(depth).east(side),Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
            var blocked=LivingCargoService.preview(level,player,context(setup),loaded,id,true,1);
            h.assertTrue(!blocked.allowed()&&"living_release_blocked".equals(blocked.reason()),"Blocked pad searched the rest of the enclosure for water or free space");
            level.removeBlock(firstDrop,false);
            var dry=LivingCargoService.preview(level,player,context(setup),loaded,id,true,1);
            h.assertTrue(dry.allowed()&&dry.amount()==1&&BlockPos.containing(dry.releases().getFirst().position()).equals(firstDrop),"Clearing the pad did not restore dry unloading");
            h.assertTrue(LivingCargoService.commit(level,player,context(setup),dry),"Dry release did not commit");
            h.assertTrue(level.getEntity(fish.getUUID())!=null,"Released fish lost its identity");h.succeed();
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 220, batch = "automatic_living_release")
    public static void automaticUnloaderReleasesIntoIndependentReachableEnclosure(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(10, 1, 9));
        var unloaderBlock = ModBlocks.AUTOMATIC_CARGO_UNLOADER.get();
        var unloaderState = unloaderBlock.defaultBlockState();
        level.setBlock(root, unloaderState, Block.UPDATE_ALL);
        unloaderBlock.setPlacedBy(level, root, unloaderState, null, ItemStack.EMPTY);
        var machine = (AutomaticCargoMachineBlockEntity) level.getBlockEntity(root);

        var penPos = helper.absolutePos(new BlockPos(15, 1, 5));
        var penBlock = ModBlocks.ENCLOSURE_CORE.get();
        var penState = penBlock.defaultBlockState().setValue(EnclosureCoreBlock.FACING, Direction.NORTH);
        level.setBlock(penPos, penState, Block.UPDATE_ALL);
        penBlock.setPlacedBy(level, penPos, penState, null, ItemStack.EMPTY);
        var pen = (EnclosureCoreBlockEntity) level.getBlockEntity(penPos);
        EnclosureTestFixture.fenceRectangle(level, penPos, 5, 5);
        helper.assertTrue(pen.isAreaUsable() && pen.tradePointId() == null, "Unbound enclosure was not usable");

        var target = root.south(5);
        level.setBlock(target, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var asset = asset(helper, UUID.randomUUID()).withPhysical(new CargoPhysicalState(
            level.dimension().location().toString(), "", "", -1, "", target, 1, 1, 1, 1));
        var sheep = EntityType.SHEEP.create(level);
        sheep.setNoAi(true);
        sheep.setColor(DyeColor.BLACK);
        sheep.setHealth(4);
        var individual = LivingCargoEntity.capture(sheep);
        var id = new LivingCargoIdentity(ResourceLocation.parse("minecraft:sheep"));
        var data = CargoDataReloadListener.INSTANCE.get();
        var entity = data.entityProperties(id.entityType()).orElseThrow();
        var definition = data.container(ResourceLocation.parse(asset.containerDefinitionId())).orElseThrow();
        var chamber = data.livingChamber(definition.id()).orElseThrow();
        var draft = new LivingCargoLoad(id, List.of(individual), entity.spaceUnits(), entity.transport(), chamber,
            TransportSession.draft(entity.transport().properties()));
        var content = cn.or15.cargoverse.cargo.transport.CargoTransportService.prepare(level, asset, draft, definition);
        var repository = CargoInstanceRepository.get(level);
        repository.save(asset.withLoad(new CargoLoad(content, new CompoundTag(), 0, "active", "", 0)));

        helper.assertTrue(PlayerTradeLogisticsTestFixture.address(machine, pen) != null, "Could not match tunnel frequency");
        helper.runAfterDelay(6, () -> {
            machine.configure(false, true, 1);
            helper.assertTrue(!AutomaticCargoUnloading.canUnload(level, machine, asset.containerId()),
                "A shared frequency bypassed the physical route");
            helper.assertTrue(PlayerTradeLogisticsTestFixture.link(machine, pen), "Could not link the enclosure");
            machine.configure(true, true, 1);
            helper.assertTrue(!AutomaticCargoUnloading.canUnload(level, machine, asset.containerId()),
                "Existing-stock mode accepted a species missing from the enclosure");
            machine.configure(false, true, 1);
            helper.assertTrue(AutomaticCargoUnloading.canUnload(level, machine, asset.containerId())
                && repository.peekById(asset.containerId()).load().units() == 1 && level.getEntity(individual.uuid()) == null,
                "The physical plan mutated stock or failed to accept living cargo");
            try (var failure = CargoTradeFaults.failAt("living.spawn")) {
                helper.assertTrue(!AutomaticCargoUnloading.unload(level, machine, asset.containerId()),
                    "A failed spawn was reported as committed");
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
            helper.assertTrue(repository.peekById(asset.containerId()).load().units() == 1
                && level.getEntity(individual.uuid()) == null && repository.livingReleases(4).isEmpty(),
                "Failed automated release lost or duplicated the individual");
            level.setBlock(root.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(machine.flight().active(level.getGameTime()), "Redstone did not dispatch living cargo");
            helper.runAfterDelay(cn.or15.cargoverse.trade.visual.CargoDroneFlight.DURATION + 2, () -> {
                var restored = level.getEntity(individual.uuid());
                helper.assertTrue(restored instanceof Sheep result && result.getColor() == DyeColor.BLACK && result.getHealth() == 4
                    && pen.region().contains(result.position()) && !repository.peekById(asset.containerId()).hasCargo(),
                    "Landing did not restore the same individual inside the enclosure");
                var settings = new AutomaticCargoLoading.Settings(id, false, 1);
                helper.assertTrue(AutomaticCargoLoading.transfer(level, root, asset.containerId(), settings, false)
                    && level.getEntity(individual.uuid()) == restored, "Living preview removed the source entity");
                helper.assertTrue(AutomaticCargoLoading.transfer(level, root, asset.containerId(), settings, true)
                    && level.getEntity(individual.uuid()) == null
                    && repository.peekById(asset.containerId()).load().content() instanceof LivingCargoLoad reloaded
                    && reloaded.entities().getFirst().uuid().equals(individual.uuid()), "Automatic loading lost the captured individual");
                helper.succeed();
            });
        });
    }

    private static PlayerTradeContext context(Setup setup) {
        return setup.inventory()!=null ? new PlayerTradeContext(setup.inventory(),setup.core())
            : PlayerTradeContext.of(setup.core().getLevel().getBlockEntity(setup.core().componentPosition(PlayerTradePointComponentType.LOADER)));
    }
    record Setup(PlayerTradePointBlockEntity core,EnclosureCoreBlockEntity packer,PlayerTradeInventory inventory) {}
    private static Setup setup(GameTestHelper helper) {return setup(helper,new BlockPos(12,1,10),true);}
    private static Setup setup(GameTestHelper helper,BlockPos relative) {return setup(helper,relative,false);}
    private static Setup setup(GameTestHelper helper,BlockPos relative,boolean dedicatedInventory) {
        var level=helper.getLevel();var root=helper.absolutePos(relative);
        var block=ModBlocks.ENCLOSURE_CORE.get();var state=block.defaultBlockState().setValue(EnclosureCoreBlock.FACING,Direction.NORTH);
        level.setBlock(root,state,Block.UPDATE_ALL);block.setPlacedBy(level,root,state,null,ItemStack.EMPTY);
        var packer=(EnclosureCoreBlockEntity)level.getBlockEntity(root);var a=packer.getBlockPos();
        for(int x=0;x<=5;x++)for(int z=0;z<=5;z++)level.setBlock(a.east(x).south(z).below(),Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        cn.or15.cargoverse.playertrade.EnclosureTestFixture.fenceRectangle(level,a,5,5);
        helper.assertTrue(packer.isAreaUsable(),"Enclosure failed");
        var pos=helper.absolutePos(new BlockPos(3,1,3));var coreBlock=ModBlocks.PLAYER_TRADE_POINT.get();var coreState=coreBlock.defaultBlockState();
        level.setBlock(pos,coreState,Block.UPDATE_ALL);coreBlock.setPlacedBy(level,pos,coreState,null,ItemStack.EMPTY);
        var core=(PlayerTradePointBlockEntity)level.getBlockEntity(pos);core.setOwner(UUID.randomUUID(),"LivingOwner");
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(packer,core),"Packer network failed");
        return new Setup(core, packer, dedicatedInventory ? EnclosureTestFixture.inventory(level, packer) : null);
    }

    private static void listSpecies(Setup setup, String species) {
        String key = "cargoverse:living/minecraft/" + species;
        setup.inventory().configureListingOffer(key, true, 1, true);
        setup.inventory().configureListingOffer(key, false, 1, true);
    }

    private static net.minecraft.server.level.ServerPlayer fundedCourier(
        net.minecraft.server.level.ServerLevel level, PlayerTradePointBlockEntity core, String name
    ) {
        var player=FakePlayerFactory.get(level,new GameProfile(core.ownerId(),name));
        var wallet=new ItemStack(cn.or15.cargoverse.registry.ModItems.VOID_SETTLEMENT_UNIT.get());
        cn.or15.cargoverse.item.VoidSettlementUnitItem.setBalance(wallet,1000);player.getInventory().setItem(0,wallet);
        var bank=wallet.copy();core.installSettlementUnit(bank);
        cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(level).register(player.getUUID(),name,0,"test",ResourceLocation.parse("cargoverse:skyport"),
            new cn.or15.cargoverse.registration.RegistrationPointDefinition(ResourceLocation.parse("test:living_registration"),"Test","cargo","S"));
        return player;
    }
    private static CargoContainerInstance asset(GameTestHelper helper,UUID owner) {
        var def=CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.parse("cargoverse:vbs/biopod_sd_s")).orElseThrow();
        var equipment=new CargoContainerSnapshot(def.displayName(),"",def.template().toString(),def.manufacturer().toString(),"S",1,def.capacity(),def.emptyMass(),List.of("living"),List.of(),CurrencyService.DEFAULT_CURRENCY_ID,0);
        var repo=CargoInstanceRepository.get(helper.getLevel());
        var asset=new CargoContainerInstance(repo.allocateId(),owner,"living-test",def.id().toString(),equipment,CargoLoad.EMPTY,new CargoPhysicalState(helper.getLevel().dimension().location().toString(),"","",-1,"",helper.absolutePos(new BlockPos(1,1,1)),1,1,1,1),"active","",0,0,BlockPos.ZERO);
        repo.save(asset);return asset;
    }
    private static Sheep sheep(GameTestHelper helper,Setup setup,int order,boolean baby,float health) {
        var mob=EntityType.SHEEP.create(helper.getLevel());mob.setUUID(new UUID(setup.core().ownerId().getMostSignificantBits(),order));mob.setNoAi(true);
        mob.setColor(order==2?DyeColor.BLACK:DyeColor.WHITE);if(baby)mob.setAge(-24000);mob.setHealth(health);
        mob.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(1+order).south(2)));helper.getLevel().addFreshEntity(mob);return mob;
    }
    @GameTest(template="rail_empty",timeoutTicks=120,batch="living_transfer")
    public static void variantsFrozenPayloadHealthAndLifoSurviveNativeTransfer(GameTestHelper h) {
        var setup=setup(h);var level=h.getLevel();var player=fundedCourier(level,setup.core(),"LivingOwner");
        var asset=asset(h,player.getUUID());var first=sheep(h,setup,1,false,8);var last=sheep(h,setup,2,true,3);
        h.runAfterDelay(5,()-> {
            listSpecies(setup, "sheep");
            var id=new LivingCargoIdentity(ResourceLocation.parse("minecraft:sheep"));
            var preview=LivingCargoService.preview(level,player,context(setup),asset,id,false,2);
            h.assertTrue(preview.allowed()&&preview.amount()==2&&preview.capacity()==5,"Space/selection incorrect: "+preview.reason());
            try(var failure=CargoTradeFaults.failAt("living.asset")) {
                h.assertTrue(!LivingCargoService.commit(level,player,context(setup),preview),"Injected capture failure committed");
            }catch(Exception error){throw new RuntimeException(error);}
            h.assertTrue(first.isAlive()&&last.isAlive()&&!CargoInstanceRepository.get(level).findById(asset.containerId()).hasCargo(),"Capture failure lost native entities or retained payload");
            h.assertTrue(LivingCargoService.commit(level,player,context(setup),preview),"Native capture failed");
            var repo=CargoInstanceRepository.get(level);var loaded=repo.findById(asset.containerId());
            h.assertTrue(first.isRemoved()&&last.isRemoved()&&!LivingCargoService.commit(level,player,context(setup),preview),"Capture retained native entity or stale preview replayed");
            var content=(LivingCargoLoad)CargoContentCodec.decode(CargoContentCodec.encode(loaded.load().content()),level.registryAccess());
            h.assertTrue(content.usedSpace()==6&&content.cargoMass()==6&&content.weakest().health()==3&&content.last(1).getFirst().uuid().equals(last.getUUID()),"Frozen space/mass/health/order lost");
            var hurt=content.damageAll(4);h.assertTrue(hurt.amount()==1&&hurt.entities().getFirst().health()==4&&hurt.damageAll(4)==null,"Damage was applied as a creature count instead of uniform HP");
            var data=CargoContainerSavedData.get(level);var reread=CargoContainerSavedData.load(data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(Objects.equals(reread.livingOwner(last.getUUID()),asset.containerId()),"Reload lost custody index");
            var duplicate=LivingTransferDurability.restore(level,content.entities().getLast(),last.position(),UUID.randomUUID());
            h.assertTrue(!level.addFreshEntity(duplicate),"Stored UUID re-entered the world");
            var unload=LivingCargoService.preview(level,player,context(setup),loaded,id,true,1);
            h.assertTrue(unload.allowed()&&unload.releases().getFirst().individual().uuid().equals(last.getUUID()),"Unload skipped LIFO");
            try(var failure=CargoTradeFaults.failAt("living.spawn")) {
                h.assertTrue(!LivingCargoService.commit(level,player,context(setup),unload),"Injected release failure committed");
            }catch(Exception error){throw new RuntimeException(error);}
            h.assertTrue(repo.findById(asset.containerId()).load().units()==2&&level.getEntity(last.getUUID())==null&&data.livingReleases(4).isEmpty(),"Release rollback duplicated or lost entity");
            h.assertTrue(LivingCargoService.commit(level,player,context(setup),unload),"Native release failed");
            var restored=(Sheep)level.getEntity(last.getUUID());
            h.assertTrue(restored!=null&&restored.getColor()==DyeColor.BLACK&&restored.isBaby()&&restored.getHealth()==3,"Native variant/age/HP/UUID not preserved");
            var remaining=repo.findById(asset.containerId());h.assertTrue(remaining.load().units()==1&&data.livingOwner(last.getUUID())==null&&data.livingReleases(4).isEmpty(),"Release retained payload/custody/intent");
            var all=LivingCargoService.preview(level,player,context(setup),remaining,id,true,5);
            h.assertTrue(all.allowed()&&all.amount()==1&&LivingCargoService.commit(level,player,context(setup),all),"Final individual failed release");
            h.assertTrue(!repo.findById(asset.containerId()).hasCargo()&&level.getEntity(first.getUUID())!=null,"Final cargo not emptied");h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=120,batch="living_batch_ejection")
    public static void batchEjectsTogetherAfterTheDoorsOpen(GameTestHelper h) {
        var setup = setup(h);
        var level = h.getLevel();
        var player = fundedCourier(level, setup.core(), "EjectionOwner");
        var asset = asset(h, player.getUUID());
        var first = sheep(h, setup, 1, false, 8);
        var second = sheep(h, setup, 2, false, 8);
        var pen = setup.packer();

        h.runAfterDelay(5, () -> {
            listSpecies(setup, "sheep");
            first.setNoAi(false);
            second.setNoAi(false);
            var species = new LivingCargoIdentity(ResourceLocation.parse("minecraft:sheep"));
            var capture = LivingCargoService.preview(level, player, context(setup), asset, species, false, 2);
            h.assertTrue(capture.amount() == 2 && pen.doorOpening(0) == 0
                && LivingCargoService.commit(level, player, context(setup), capture),
                "Could not prepare a two-creature batch");
            h.assertTrue(first.isRemoved() && second.isRemoved(), "Intake animation delayed native capture");
            h.runAfterDelay(3, () -> {
                h.assertTrue(pen.doorOpening(0) > 0 && pen.doorOpening(0) < 1, "Doors did not open for intake");
            });
            h.runAfterDelay(30, () -> ejectBatch(h, setup, player, asset, species, first.getUUID(), second.getUUID()));
        });
    }

    private static void ejectBatch(GameTestHelper h, Setup setup, net.minecraft.server.level.ServerPlayer player,
                                  CargoContainerInstance asset, LivingCargoIdentity species, UUID first, UUID second) {
        var level = h.getLevel();
        var pen = setup.packer();
        h.assertTrue(pen.doorOpening(0) == 0, "Doors did not close after intake");
        var repository = CargoInstanceRepository.get(level);
        var release = LivingCargoService.preview(level, player, context(setup),
            repository.findById(asset.containerId()), species, true, 2);
        h.assertTrue(release.amount() == 2 && LivingCargoService.commit(level, player, context(setup), release),
            "Batch did not commit");
        var one = (Sheep) level.getEntity(first);
        var two = (Sheep) level.getEntity(second);
        h.assertTrue(one != null && two != null && !repository.peekById(asset.containerId()).hasCargo(),
            "Batch did not restore both original entities");
        var oneOrigin = one.position();
        var twoOrigin = two.position();
        h.runAfterDelay(3, () -> {
            h.assertTrue(pen.doorOpening(0) > 0 && pen.doorOpening(0) < 1, "Doors did not open gradually");
            h.assertTrue(one.position().equals(oneOrigin) && two.position().equals(twoOrigin),
                "One of the creatures moved before the doors opened");
        });
        h.runAfterDelay(8, () -> {
            h.assertTrue(pen.doorOpening(0) > 1, "Doors stopped rebounding before the batch cleared");
            h.assertTrue(one.getY() > oneOrigin.y && two.getY() > twoOrigin.y
                && one.getZ() > oneOrigin.z && two.getZ() > twoOrigin.z,
                "The batch did not move up and out together: " + one.position() + " / " + two.position());
        });
        h.runAfterDelay(14, () -> {
            h.assertTrue(pen.doorOpening(0) == 1, "Doors did not settle open before closing");
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(pen.doorOpening(0) == 0, "Doors did not close after release");
            h.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=120,batch="living_recovery")
    public static void pendingReleaseRecoversOnceAndKeepsUuidConflicts(GameTestHelper h) {
        var setup=setup(h);var level=h.getLevel();var live=sheep(h,setup,1,false,5);
        h.runAfterDelay(5,()-> {
            var individual=LivingCargoEntity.capture(live);var position=live.position();live.discard();
            var token=LivingTransferDurability.intent(level,individual,position);var data=CargoContainerSavedData.get(level);data.persistLivingTransfer(level);
            h.runAfterDelay(3,()-> {
                h.assertTrue(level.getEntity(individual.uuid()) instanceof Sheep&&data.livingReleases(4).isEmpty(),"Pending native release did not recover");
                var conflict=LivingTransferDurability.intent(level,individual,position);data.persistLivingTransfer(level);
                h.runAfterDelay(3,()-> {
                    h.assertTrue(data.livingReleases(4).containsKey(conflict)&&level.getEntitiesOfClass(Sheep.class,setup.packer().region().bounds()).size()==1,"UUID conflict replaced or duplicated a live entity");
                    data.completeLivingRelease(conflict);h.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=150,batch="living_public_confirmation")
    public static void publicConfirmationAndNativeChangesUseSharedTerminals(GameTestHelper h) {
        var setup=setup(h,new BlockPos(16,1,14));var level=h.getLevel();var core=setup.core();
        CargoTransferConfirmationGameTests.bindArea(h,core,false,new BlockPos(8,1,1));
        CargoTransferConfirmationGameTests.bindArea(h,core,true,new BlockPos(8,1,9));
        var first=sheep(h,setup,1,false,8);var last=sheep(h,setup,2,true,3);
        h.runAfterDelay(5,()-> {
            h.assertTrue(PlayerTradeLogisticsTestFixture.connect(setup.packer(),core),"Packer reroute failed after terminal construction");
            var player=fundedCourier(level,core,"LivingPublic");
            h.assertTrue(core.livingWarehouseAvailable()&&!context(setup).livingWarehouseRows().isEmpty(),"Packer unavailable after terminal setup: bound="+setup.packer().tradePointId()+", area="+setup.packer().isAreaUsable()+", components="+core.componentPositions(PlayerTradePointComponentType.ENCLOSURE_CORE)+", rows="+context(setup).livingWarehouseRows());
            var quoteTerminal=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(core.componentPosition(PlayerTradePointComponentType.LOADER));
            String key="cargoverse:living/minecraft/sheep";quoteTerminal.inventory().configureListingOffer(key,true,7,true);quoteTerminal.inventory().configureListingOffer(key,false,3,true);h.assertTrue(core.isAvailable(),"Core activation failed");PlayerTradeLogisticsNetwork.get(level).tick(level);
            h.assertTrue(core.isOperational()&&core.hasStock()&&core.handlesCargo(),"Living-only point did not operate: operating="+core.isOperational()+", stock="+core.hasStock()+", handles="+core.handlesCargo()+", wallet="+core.hasSettlementUnit()+", living="+core.livingWarehouseAvailable()+", rows="+context(setup).livingWarehouseRows());
            var saved=core.saveWithoutMetadata(level.registryAccess());core.loadWithComponents(saved,level.registryAccess());
            h.assertTrue(quoteTerminal.inventory().listing(key).salePrice()==7&&quoteTerminal.inventory().listing(key).purchasePrice()==3,"Living quote lost on reload");
            var loader=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(core.componentPosition(PlayerTradePointComponentType.LOADER));
            var unloader=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(core.componentPosition(PlayerTradePointComponentType.UNLOADER));
            unloader.inventory().configureListingOffer(key,false,3,true);
            var repo=CargoInstanceRepository.get(level);var asset=asset(h,player.getUUID());
            repo.save(asset.withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",h.absolutePos(new BlockPos(10,1,3)),1,1,1,1)));
            player.setPos(loader.getBlockPos().getCenter());loader.setRequestedUnits(2);
            h.assertTrue(loader.scanContainer(), "Living loader scan was rejected");
            h.assertTrue(loader.executeTransaction(player),"Living loader did not open shared confirmation");var token=CargoTransferTestAccess.pendingToken(player);
            h.assertTrue(token!=null&&!repo.findById(asset.containerId()).hasCargo()&&first.isAlive(),"Preview captured creatures");
            var draft=CargoTransferOrderDraft.forSelection(cn.or15.cargoverse.network.CargoTransferOrderPacket.Operation.LOAD,loader.getBlockPos(),core.tradePointId().toString(),asset.containerId(),key,2);
            var before=CargoTransferPreviewService.create(player,level,draft).fingerprint();last.setAge(-23000);last.setPos(last.position().add(.1,0,.1));
            h.assertTrue(before.equals(CargoTransferPreviewService.create(player,level,draft).fingerprint()),"Native position/age timer changes needlessly invalidated confirmation");
            last.setHealth(2);CargoTransferOrderService.confirm(player,loader.getBlockPos(),token);
            h.assertTrue(!repo.findById(asset.containerId()).hasCargo(),"Changed individual NBT committed without renewed confirmation");
            CargoTransferOrderService.confirm(player,loader.getBlockPos(),token);
            h.assertTrue(repo.findById(asset.containerId()).load().units()==2&&core.walletBalance()==1014&&CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)==986,"Public living settlement failed");
            CargoTransferOrderService.confirm(player,loader.getBlockPos(),token);
            h.assertTrue(core.walletBalance()==1014,"Replayed living confirmation charged twice");
            var view=CargoInspectionProjection.create(level,player,repo.findById(asset.containerId()));
            h.assertTrue(view.living()!=null&&view.living().minimumHealth()==2&&view.living().usedSpace()==6&&view.living().count()==2&&!view.readings().isEmpty(),"PDA minimum health missing");
            h.assertTrue(new CargoInspectionView.RemainingSpace(CargoKind.LIVING,view.living().capacity()-6)
                .equals(view.remainingSpace()),"PDA free space did not deduct occupied chamber slots");
            h.assertTrue(new CargoInspectionView.RemainingSpace(CargoKind.LIVING,view.living().capacity())
                .equals(CargoInspectionProjection.create(level,player,asset).remainingSpace()),"Empty living PDA used the wrong capacity");
            repo.save(repo.findById(asset.containerId()).withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",h.absolutePos(new BlockPos(10,1,11)),1,1,1,1)));
            var sale=LivingCargoService.preview(level,player,PlayerTradeContext.of(unloader),repo.findById(asset.containerId()),new LivingCargoIdentity(ResourceLocation.parse("minecraft:sheep")),true,1);
            try(var failure=CargoTradeFaults.failAt("living.point_statistics")) {
                h.assertTrue(!LivingCargoService.commit(level,player,PlayerTradeContext.of(unloader),sale),"Injected public settlement failure succeeded");
            }catch(Exception error){throw new RuntimeException(error);}
            h.assertTrue(repo.findById(asset.containerId()).load().units()==2&&level.getEntity(last.getUUID())==null&&core.walletBalance()==1014
                &&CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)==986,"Public release rollback lost cargo or money");
            player.setPos(unloader.getBlockPos().getCenter());unloader.setRequestedUnits(1);
            h.assertTrue(unloader.scanContainer(), "Living unloader scan was rejected");
            h.assertTrue(unloader.executeTransaction(player),"Living unloader did not open shared confirmation");token=CargoTransferTestAccess.pendingToken(player);
            CargoTransferOrderService.confirm(player,unloader.getBlockPos(),token);
            h.assertTrue(repo.findById(asset.containerId()).load().units()==1&&level.getEntity(last.getUUID())!=null&&core.walletBalance()==1011,"Public LIFO unload failed");
            h.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=100,batch="living_slots_only")
    public static void oversizedIndividualsUseDeclaredSlotsWithoutDimensionAdmission(GameTestHelper h) {
        var setup=setup(h);var level=h.getLevel();var player=fundedCourier(level,setup.core(),"SlotsOwner");
        var asset=asset(h,player.getUUID());var cows=new ArrayList<net.minecraft.world.entity.animal.Cow>();
        for(int i=0;i<5;i++) {
            var cow=EntityType.COW.create(level);cow.setNoAi(true);cow.setNoGravity(true);
            cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(3);
            cow.setPos(Vec3.atBottomCenterOf(setup.packer().getBlockPos().east(2).south(2)));
            level.addFreshEntity(cow);cows.add(cow);
        }
        h.runAfterDelay(5,()-> {
            h.assertTrue(cows.getFirst().getBbWidth()>1.5&&cows.getFirst().getBbHeight()>2,"Oversize regression fixture not scaled");
            listSpecies(setup, "cow");
            var id=new LivingCargoIdentity(ResourceLocation.parse("minecraft:cow"));
            var preview=LivingCargoService.preview(level,player,context(setup),asset,id,false,5);
            h.assertTrue(preview.allowed()&&preview.amount()==4&&preview.capacity()==4,"Cow size overrode declared 4-slot consumption: "+preview.reason());
            h.assertTrue(LivingCargoService.commit(level,player,context(setup),preview),"Oversized animal capture rejected");
            var loaded=CargoInstanceRepository.get(level).findById(asset.containerId());var content=(LivingCargoLoad)loaded.load().content();
            h.assertTrue(content.usedSpace()==16&&cows.stream().filter(cow->!cow.isRemoved()).count()==1,"Capture ignored slot capacity");
            var raw=LivingCargoLoadCodec.encode(content);
            h.assertTrue(!raw.getCompound("Chamber").contains("Width")&&!raw.getList("Individuals",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).contains("Width"),"Obsolete dimension metadata still serialized");
            h.assertTrue(((LivingCargoLoad)CargoContentCodec.decode(CargoContentCodec.encode(content),level.registryAccess())).usedSpace()==16,"Slot-only payload reload failed");h.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=80,batch="living_payload_budget")
    public static void populationCanExceed256ButSerializedDataCannotExceedBudget(GameTestHelper h) {
        var level=h.getLevel();var mob=EntityType.SHEEP.create(level);var base=LivingCargoEntity.capture(mob);
        var individuals=new ArrayList<LivingCargoEntity>();
        for(int i=0;i<300;i++) {
            var tag=base.data();var uuid=UUID.randomUUID();tag.putUUID("UUID",uuid);
            individuals.add(new LivingCargoEntity(uuid,tag,base.health(),base.maxHealth()));
        }
        var definition=CargoDataReloadListener.INSTANCE.get().entityProperties(ResourceLocation.parse("minecraft:sheep")).orElseThrow();
        var session=initializedSession(definition.transport().properties());
        var chamber=new LivingChamber(65536,4194304);
        var content=new LivingCargoLoad(new LivingCargoIdentity(definition.entity()),individuals,definition.spaceUnits(),definition.transport(),chamber,session);
        var decoded=(LivingCargoLoad)CargoContentCodec.decode(CargoContentCodec.encode(content),level.registryAccess());
        h.assertTrue(decoded.amount()==300&&decoded.usedSpace()==900,"An independent entity-count limit remained");
        boolean rejected=false;
        try {new LivingCargoLoad(content.identity(),individuals,content.spacePerEntity(),content.transport(),new LivingChamber(65536,65536),session);}
        catch(IllegalArgumentException expected){rejected=true;}
        h.assertTrue(rejected,"Accumulated serialized payload exceeded the container budget");
        var big=base.data();big.putByteArray("LargeAddonState",new byte[70000]);var large=new LivingCargoEntity(base.uuid(),big,base.health(),base.maxHealth());
        h.assertTrue(!chamber.accepts(large),"Oversized individual bypassed its data budget");h.succeed();
    }

    private static TransportSession initializedSession(TransportProperties properties) {
        var draft = TransportSession.draft(properties);
        var observation = new TransportObservation(0, "station", 20.0, 1.0, false, 0, null, 0.0, 0.0, false);
        var state = TransportEvaluator.initialize(draft.rules(), draft.settings(), observation);
        return new TransportSession(draft.rules(), draft.settings(), state, draft.impactSampler());
    }
}
