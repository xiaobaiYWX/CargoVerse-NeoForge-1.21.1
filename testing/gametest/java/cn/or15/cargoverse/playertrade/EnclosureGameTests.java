package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_biological")
@PrefixGameTestTemplate(false)
public final class EnclosureGameTests {
    private static int markings(net.minecraft.server.level.ServerLevel level,BlockPos pos) {
        return level.getBlockState(pos).getValue(EnclosureFenceBlock.MARKINGS);
    }
    private static EnclosureCoreBlockEntity packer(GameTestHelper helper,BlockPos root,Direction facing) {
        var block=ModBlocks.ENCLOSURE_CORE.get();
        var state=block.defaultBlockState().setValue(EnclosureCoreBlock.FACING,facing);
        helper.getLevel().setBlock(root,state,Block.UPDATE_ALL);
        block.setPlacedBy(helper.getLevel(),root,state,null,ItemStack.EMPTY);
        return (EnclosureCoreBlockEntity)helper.getLevel().getBlockEntity(root);
    }
    @GameTest(template="rail_empty",timeoutTicks=60)
    public static void enclosurePortsBreakRepairAndPlaneInEveryFacing(GameTestHelper helper) {
        var level=helper.getLevel(); var root=helper.absolutePos(new BlockPos(10,1,10));
        for(var facing:Direction.Plane.HORIZONTAL) {
            var packer=packer(helper,root,facing);
            var fences=EnclosureTestFixture.fenceRectangle(level,root,5,5);
            helper.assertTrue(packer.isAreaUsable() && packer.region().bounds().minY==root.getY(),"Core plane mismatch");
            for(var part:EnclosureCoreBlock.Part.values())for(var direction:Direction.values()) {
                var state=packer.getBlockState().setValue(EnclosureCoreBlock.PART,part);
                helper.assertTrue(!PlayerTradeLogisticsEndpoints.connects(state,direction),"Enclosure still exposes a direct tunnel port");
                helper.assertTrue(PlayerTradeLogisticsEndpoints.controller(part.position(root,facing),state).equals(root),"Wrong core address");
            }
            int sockets=0;
            for(var part:EnclosureCoreBlock.Part.values())for(var direction:Direction.values())
                if(EnclosureCoreBlock.fenceSocket(packer.getBlockState().setValue(EnclosureCoreBlock.PART,part),direction))sockets++;
            helper.assertTrue(sockets==2,"Body gained additional fence sockets");
            var builder=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"FenceBuilder"));
            for(var part:List.of(EnclosureCoreBlock.Part.BOTTOM_BACK_LEFT,EnclosureCoreBlock.Part.BOTTOM_BACK_RIGHT)) {
                var outward=part==EnclosureCoreBlock.Part.BOTTOM_BACK_LEFT?facing.getCounterClockWise():facing.getClockWise();
                var at=part.position(root,facing).relative(outward);
                level.removeBlock(at,false);
                var context=new net.minecraft.world.item.context.BlockPlaceContext(builder,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new ItemStack(ModBlocks.ENCLOSURE_FENCE.get()),new net.minecraft.world.phys.BlockHitResult(at.getCenter(),Direction.UP,at,false));
                var placed=ModBlocks.ENCLOSURE_FENCE.get().getStateForPlacement(context);
                var property=net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(outward.getOpposite());
                helper.assertTrue(placed.getValue(property),"Native fence placement left a gap at core socket: "+facing+"/"+part);
                level.setBlock(at,placed,Block.UPDATE_ALL);
            }
            var gap=fences.getFirst(); level.removeBlock(gap,false);
            helper.assertTrue(!packer.isAreaUsable(),"Broken perimeter retained cached region");
            level.setBlock(gap.above(),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
            helper.assertTrue(!packer.isAreaUsable(),"Fence on another plane closed the ring");
            level.removeBlock(gap.above(),false);
            level.setBlock(gap,ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
            helper.assertTrue(packer.isAreaUsable(),"Repair did not restore region");
            var tag=packer.saveWithoutMetadata(level.registryAccess());packer.loadWithComponents(tag,level.registryAccess());
            helper.assertTrue(packer.isAreaUsable(),"Core persistence lost derived region");
            for(var pos:fences) level.removeBlock(pos,false);
            level.removeBlock(root,false);
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=60)
    public static void bridgeMergeSharedCoresAndPerimeterLimit(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(5,1,5));
        var left=packer(helper,root,Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root,4,6);
        var right=packer(helper,root.east(10),Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root.east(10),4,6);
        for(int x=5;x<8;x++)level.setBlock(root.east(x).south(3),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.assertTrue(left.region().boundary().size()==24 && right.region().boundary().size()==24 && left.region()!=right.region(),"One bridge merged rings");
        for(int x=5;x<8;x++)level.setBlock(root.east(x).south(5),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.assertTrue(left.region().boundary().size()==52 && left.region()==right.region(),"Cores did not share the merged outer ring");
        int limit=cn.or15.cargoverse.config.CargoVerseConfig.enclosureMaxPerimeter.get();
        try {
            cn.or15.cargoverse.config.CargoVerseConfig.enclosureMaxPerimeter.set(40);
            helper.assertTrue(!left.isAreaUsable()&&!right.isAreaUsable(),"Extra core reset perimeter or fell back to an inner ring");
        } finally { cn.or15.cargoverse.config.CargoVerseConfig.enclosureMaxPerimeter.set(limit); }
        helper.assertTrue(left.region()==right.region(),"Restoring limit left stale cache");
        level.removeBlock(root.east(6).south(5),false);
        helper.assertTrue(left.region().boundary().size()==24 && right.region().boundary().size()==24,"Removing the second bridge did not split rings");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void markingsFollowOnlyOuterBoundaryAndRecoverAfterReload(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(8,1,8));
        var core=packer(helper,root,Direction.NORTH);var fences=EnclosureTestFixture.fenceRectangle(level,root,5,5);
        var junction=root.east(5).south(3);var branch=junction.east();
        level.setBlock(branch,ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.runAfterDelay(15,()->{
            for(var fence:fences)helper.assertTrue(markings(level,fence)!=0,"Valid perimeter fence was not marked");
            helper.assertTrue(markings(level,branch)==0,"Dangling branch was marked");
            helper.assertTrue(markings(level,junction)==(EnclosureFenceBlock.markingBit(Direction.NORTH)|EnclosureFenceBlock.markingBit(Direction.SOUTH)),"Marking followed a branch instead of the perimeter");
            var gap=fences.getFirst();level.removeBlock(gap,false);
            helper.runAfterDelay(15,()->{
                for(var fence:fences)if(!fence.equals(gap))helper.assertTrue(markings(level,fence)==0,"Broken enclosure kept markings");
                level.setBlock(gap,ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
                helper.runAfterDelay(15,()->{
                    helper.assertTrue(core.isAreaUsable()&&markings(level,junction)!=0,"Repair did not restore markings");
                    // Simulate a saved visual flag on a non-boundary fence, then a chunk reload.
                    level.setBlock(branch,level.getBlockState(branch).setValue(EnclosureFenceBlock.MARKINGS,15),Block.UPDATE_CLIENTS);
                    cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas.chunkLoaded(level,new net.minecraft.world.level.ChunkPos(branch));
                    helper.runAfterDelay(15,()->{
                        helper.assertTrue(markings(level,branch)==0&&markings(level,junction)!=0,"Reload retained stale flags or erased a valid boundary");
                        level.removeBlock(root,false);
                        helper.runAfterDelay(15,()->{
                            for(var fence:fences)helper.assertTrue(markings(level,fence)==0,"Removing the last core retained fence markings");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void mergedMarkingsHideInternalFenceAndSurviveAnotherCoreRemoval(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(5,1,5));
        var left=packer(helper,root,Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root,4,6);
        var right=packer(helper,root.east(10),Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root.east(10),4,6);
        var bridge=root.east(6).south(3);var inner=root.east(4).south(4);
        for(int x=5;x<8;x++)level.setBlock(root.east(x).south(3),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.runAfterDelay(15,()->{
            helper.assertTrue(markings(level,bridge)==0&&markings(level,inner)!=0,"Single bridge was marked as a merged perimeter");
            for(int x=5;x<8;x++)level.setBlock(root.east(x).south(5),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
            helper.runAfterDelay(15,()->{
                helper.assertTrue(left.region()==right.region()&&markings(level,bridge)!=0&&markings(level,inner)==0,"Merged marking retained an internal divider");
                level.removeBlock(root,false);
                helper.runAfterDelay(15,()->{
                    helper.assertTrue(right.isAreaUsable(),"Remaining core lost its closed boundary");
                    for(var pos:right.region().boundary())if(level.getBlockState(pos).is(ModBlocks.ENCLOSURE_FENCE.get()))
                        helper.assertTrue(markings(level,pos)!=0,"Removing one core erased another valid enclosure's markings");
                    helper.assertTrue(markings(level,root.west(2).south(2))==0,"Removed enclosure retained an obsolete outer edge");
                    helper.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void livingStorageRequiresDesignatedEntranceLinkerAndPhysicalRoute(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(12,1,10));
        var enclosure=packer(helper,root,Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root,5,5);
        var inlet=root.west(2);
        level.setBlock(inlet,ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(),Block.UPDATE_ALL);
        var shape=PlayerTradeTunnelConnections.effective(level,inlet);
        helper.assertTrue(!shape.planarPort(Direction.EAST),"Tunnel visually connected directly to enclosure");
        helper.assertTrue(!new PlayerTradeInventory(enclosure).livingWarehouseAvailable(),"Core-rooted inventory bypassed entrance/linker");
        level.removeBlock(inlet,false);
        var inventory=EnclosureTestFixture.inventory(level,enclosure);
        var terminal=level.getBlockEntity(inventory.getBlockPos());
        var entrance=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(inlet);
        PlayerTradeLogisticsNetwork.get(level).reachable(level,inventory.getBlockPos());
        helper.runAfterDelay(5,()->{
            helper.assertTrue(enclosure.tradePointId()==null&&inventory.livingWarehouseAvailable()
                &&!PlayerTradeLivingInventory.transferRegions(inventory).isEmpty(),"Independent enclosure adapter did not provide stock and transfer access");
            for(var direction:Direction.values()) {
                var at=inlet.relative(direction);
                if(level.getBlockEntity(at) instanceof TunnelLinkerBlockEntity linker&&linker.supportPosition().equals(inlet))level.removeBlock(at,false);
            }
            helper.assertTrue(!inventory.livingWarehouseAvailable(),"Missing linker retained living warehouse access");
            var wrong=root.east(2);
            level.setBlock(wrong,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState().setValue(LogisticsTunnelEntranceBlock.FACING,Direction.EAST),Block.UPDATE_ALL);
            PlayerTradeLogisticsTestFixture.address(terminal,level.getBlockEntity(wrong));
            helper.assertTrue(!inventory.livingWarehouseAvailable(),"Entrance attached outside the designated socket accessed the enclosure");
            level.removeBlock(wrong,false);
            helper.assertTrue(PlayerTradeLogisticsTestFixture.link(terminal,entrance),"Could not restore enclosure entrance route");
            PlayerTradeLogisticsNetwork.get(level).reachable(level,inventory.getBlockPos());
            helper.runAfterDelay(5,()->{
                helper.assertTrue(!PlayerTradeLivingInventory.transferRegions(inventory).isEmpty(),"Restored entrance route remained blocked");
                level.removeBlock(inlet.west(),false);
                helper.assertTrue(inventory.livingWarehouseAvailable()&&PlayerTradeLivingInventory.transferRegions(inventory).isEmpty(),"Disconnected tunnel either hid linked stock or allowed a transfer");
                helper.succeed();
            });
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void recognitionCapacityIsSharedAcrossSpeciesCoresAndTerminals(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(12,1,10));
        var enclosure=packer(helper,root,Direction.NORTH);EnclosureTestFixture.fenceRectangle(level,root,5,5);
        for(int x=0;x<=2;x++)level.removeBlock(root.east(x).south(6),false);
        var second=packer(helper,root.east().south(7),Direction.SOUTH);
        helper.assertTrue(enclosure.region()==second.region()&&enclosure.region().capacity()==6,"Extra core changed the enclosure capacity");
        var firstInventory=EnclosureTestFixture.inventory(level,enclosure);
        var at=root.offset(5,0,-5);var block=ModBlocks.PLAYER_CONTAINER_LOADER.get();
        level.setBlock(at,block.defaultBlockState(),Block.UPDATE_ALL);block.setPlacedBy(level,at,block.defaultBlockState(),null,ItemStack.EMPTY);
        var terminal=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(at);
        helper.assertTrue(PlayerTradeLogisticsTestFixture.link(terminal,enclosure),"Second terminal could not share enclosure entrance");
        var mobs=new ArrayList<net.minecraft.world.entity.Mob>();
        for(int index=1;index<=10;index++) {
            var mob=(index<=3||index==7?EntityType.SHEEP:EntityType.CHICKEN).create(level);
            mob.setUUID(new UUID(0,index));mob.setNoAi(true);mob.setPos(Vec3.atBottomCenterOf(root.east(2).south(3)));
            level.addFreshEntity(mob);mobs.add(mob);
        }
        for(var inventory:List.of(firstInventory,terminal.inventory())) {
            var rows=inventory.livingWarehouseRows();
            helper.assertTrue(rows.stream().mapToInt(PlayerWarehouseRow::units).sum()==6,"Species or terminal selection bypassed shared capacity");
            helper.assertTrue(rows.stream().allMatch(row->row.capacity()==6),"Warehouse still reports unlimited capacity");
            var sheep=inventory.livingCandidates(net.minecraft.resources.ResourceLocation.parse("minecraft:sheep"));
            var chicken=inventory.livingCandidates(net.minecraft.resources.ResourceLocation.parse("minecraft:chicken"));
            helper.assertTrue(sheep.size()==3&&chicken.size()==3,"Species filtering took place before the shared cap");
        }
        helper.assertTrue(mobs.stream().allMatch(net.minecraft.world.entity.Mob::isAlive),"Recognition deleted manually added excess");
        helper.assertTrue(!new cn.or15.cargoverse.playertrade.enclosure.EnclosureAdmission(level,List.of(enclosure.region(),second.region())).hasSpace(),"Overfilled enclosure admitted more creatures");
        mobs.getFirst().discard();
        helper.assertTrue(firstInventory.livingCandidates(net.minecraft.resources.ResourceLocation.parse("minecraft:sheep")).stream().anyMatch(mob->mob.getUUID().equals(new UUID(0,7))),"Freed recognition slot did not admit the next creature");
        mobs.forEach(net.minecraft.world.entity.Mob::discard);helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void instrumentsFollowTopologyAndAnyMemberRemovesWholeCore(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(8,1,8));
        var core=packer(helper,root,Direction.NORTH);var fences=EnclosureTestFixture.fenceRectangle(level,root,5,5);
        helper.runAfterDelay(15,()->{
            helper.assertTrue(core.displayComplete()&&core.displayPerimeter()==24,"Instruments did not receive valid perimeter");
            helper.assertTrue(core.displayArea()==24&&core.displayCapacity()==6,"Area/capacity instruments disagree with the enclosure geometry");
            var initial=core.getUpdateTag(level.registryAccess());
            helper.assertTrue(initial.getBoolean("DisplayComplete")&&initial.getInt("DisplayPerimeter")==24,"Client update omitted instrument data");
            helper.assertTrue(initial.getInt("DisplayArea")==24,"Client update omitted interior area");
            level.removeBlock(fences.getFirst(),false);
            helper.runAfterDelay(15,()->{
                helper.assertTrue(!core.displayComplete()&&core.displayPerimeter()==0,"Broken enclosure retained complete readout");
                helper.assertTrue(core.displayArea()==0&&core.displayCapacity()==0,"Broken enclosure retained area/capacity readouts");
                level.setBlock(fences.getFirst(),ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
                helper.runAfterDelay(15,()->{
                    helper.assertTrue(core.displayComplete()&&core.getUpdateTag(level.registryAccess()).getLong("UiRevision")>initial.getLong("UiRevision"),"Repair did not update readouts");
                    level.removeBlock(EnclosureCoreBlock.Part.TOP_BACK_CENTER.position(root,Direction.NORTH),false);
                    for(var part:EnclosureCoreBlock.Part.values())helper.assertTrue(!level.getBlockState(part.position(root,Direction.NORTH)).is(ModBlocks.ENCLOSURE_CORE.get()),"Orphaned core member after teardown");
                    helper.assertTrue(!core.isAreaUsable(),"Removed core kept usable region");helper.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void concaveStockAndCandidatesExcludeBoundingBoxNotch(GameTestHelper helper) {
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(3,1,3));
        var enclosure=packer(helper,root,Direction.NORTH);
        var vertices=List.of(root.west(2).south(),root.east(6).south(),root.east(6).south(4),root.east(3).south(4),root.east(3).south(7),root.west(2).south(7));
        for(int index=0;index<vertices.size();index++) {
            var a=vertices.get(index);var b=vertices.get((index+1)%vertices.size());
            for(int x=Math.min(a.getX(),b.getX());x<=Math.max(a.getX(),b.getX());x++)
                for(int z=Math.min(a.getZ(),b.getZ());z<=Math.max(a.getZ(),b.getZ());z++) {
                    var pos=new BlockPos(x,root.getY(),z);
                    if(!(z==root.getZ()+1&&x>=root.getX()-1&&x<=root.getX()+1))level.setBlock(pos,ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
                }
        }
        var inside=EntityType.SHEEP.create(level);inside.setNoAi(true);inside.setPos(Vec3.atBottomCenterOf(root.east(1).south(5)));level.addFreshEntity(inside);
        var outside=EntityType.SHEEP.create(level);outside.setNoAi(true);outside.setPos(Vec3.atBottomCenterOf(root.east(4).south(5)));level.addFreshEntity(outside);
        var inventory=EnclosureTestFixture.inventory(level,enclosure);
        helper.assertTrue(inventory.livingWarehouseRows().stream().anyMatch(row->row.cargoGoodId().equals("cargoverse:living/minecraft/sheep")&&row.units()==1),"Notch counted as stock");
        helper.assertTrue(inventory.livingCandidates(net.minecraft.resources.ResourceLocation.parse("minecraft:sheep")).equals(List.of(inside)),"Notch was eligible for capture");
        inside.discard();outside.discard();helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void liveSpeciesStockAggregatesVariantsAndDisconnectsSafely(GameTestHelper helper) {
        var level=helper.getLevel(); var root=helper.absolutePos(new BlockPos(12,1,10));
        var packer=packer(helper,root,Direction.NORTH); var rods=EnclosureTestFixture.fenceRectangle(level,root,5,5);
        helper.assertTrue(packer.isAreaUsable(),"Enclosure did not form");
        var block=ModBlocks.PLAYER_TRADE_POINT.get(); var pos=helper.absolutePos(new BlockPos(3,1,3));
        var state=block.defaultBlockState().setValue(PlayerTradePointBlock.FACING,Direction.NORTH);
        level.setBlock(pos,state,Block.UPDATE_ALL); block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var core=(PlayerTradePointBlockEntity)level.getBlockEntity(pos);
        helper.assertTrue(core.setOwner(UUID.randomUUID(),"BioOwner"),"Core registration failed");
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(packer,core),"North inlet did not bind directly without receiver");
        var at=Vec3.atBottomCenterOf(packer.getBlockPos().east(2).south(2));
        var white=EntityType.SHEEP.create(level); var black=EntityType.SHEEP.create(level);
        white.setNoAi(true); black.setNoAi(true); black.setColor(DyeColor.BLACK); black.setAge(-24000); black.setHealth(3);
        white.setPos(at); black.setPos(at.add(1,0,0)); level.addFreshEntity(white); level.addFreshEntity(black);
        var chicken=EntityType.CHICKEN.create(level); chicken.setNoAi(true); chicken.setPos(at.add(0,0,1)); level.addFreshEntity(chicken);
        var bat=EntityType.BAT.create(level); bat.setNoAi(true); bat.setPos(at.add(1,0,1)); level.addFreshEntity(bat);
        var inventory=EnclosureTestFixture.inventory(level,packer);
        helper.runAfterDelay(3,()->{
            var rows=inventory.livingWarehouseRows();
            helper.assertTrue(inventory.livingWarehouseAvailable() && PlayerWarehouseType.LIVING.connected(inventory.connectedWarehouses()),"Living connection not reported");
            helper.assertTrue(rows.size()==3 && rows.stream().anyMatch(r->r.cargoGoodId().equals("cargoverse:living/minecraft/bat") && r.units()==1) && rows.stream().anyMatch(r->r.cargoGoodId().equals("cargoverse:living/minecraft/sheep") && r.units()==2),"Configured species or variant aggregation incorrect: "+rows);
            helper.assertTrue(black.isAlive() && black.getColor()==DyeColor.BLACK && black.isBaby() && black.getHealth()==3,"Recognition mutated an individual");
            var owner=packer.tradePointId();
            level.removeBlock(rods.getFirst(),false);
            helper.assertTrue(!inventory.livingWarehouseAvailable() && inventory.livingWarehouseRows().isEmpty(),"Invalidated area served stale stock");
            helper.assertTrue(Objects.equals(owner,packer.tradePointId()),"Missing local area unnecessarily disconnected the endpoint");
            PlayerTradeLogisticsTestFixture.disconnect(packer);
            helper.assertTrue(packer.tradePointId()==null && inventory.livingWarehouseRows().isEmpty(),"Disconnected stock remained usable");
            white.discard(); black.discard(); chicken.discard(); bat.discard(); helper.succeed();
        });
    }
}
