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
public final class BioPackerGameTests {
    private static PlayerBioPackerBlockEntity packer(GameTestHelper helper,BlockPos root,Direction facing) {
        var block=ModBlocks.PLAYER_BIO_PACKER.get();
        var state=block.defaultBlockState().setValue(PlayerBioPackerBlock.FACING,facing);
        helper.getLevel().setBlock(root,state,Block.UPDATE_ALL);
        block.setPlacedBy(helper.getLevel(),root,state,null,ItemStack.EMPTY);
        return (PlayerBioPackerBlockEntity)helper.getLevel().getBlockEntity(root);
    }
    private static List<BlockPos> rods(GameTestHelper helper,PlayerBioPackerBlockEntity packer) {
        var a=packer.markerGroundPosition();
        var rods=List.of(a.east(5),a.south(5),a.east(5).south(5));
        for(var pos:rods) helper.getLevel().setBlock(pos,ModBlocks.PLAYER_BIOLOGICAL_AREA_MARKER.get().defaultBlockState(),Block.UPDATE_ALL);
        return rods;
    }
    @GameTest(template="rail_empty",timeoutTicks=60)
    public static void yellowAreaPortsAndTeardownInEveryFacing(GameTestHelper helper) {
        var level=helper.getLevel(); var root=helper.absolutePos(new BlockPos(10,1,10));
        for(var facing:Direction.Plane.HORIZONTAL) {
            var packer=packer(helper,root,facing); var rods=rods(helper,packer);
            helper.assertTrue(PlayerTradeAreaFormationService.form(level,PlayerBioPackerBlock.Part.MAST.position(root,facing))==PlayerTradeAreaFormationService.Result.SUCCESS,"Mast did not form yellow area: "+facing);
            helper.assertTrue(packer.isAreaUsable() && packer.areaBounds().minY==root.getY(),"Visual height leaked into detection");
            for(var part:PlayerBioPackerBlock.Part.values()) for(var direction:Direction.values()) {
                var state=packer.getBlockState().setValue(PlayerBioPackerBlock.PART,part);
                helper.assertTrue(PlayerTradeLogisticsEndpoints.connects(state,direction)==(part==PlayerBioPackerBlock.Part.CONTROLLER && direction==facing),"Wrong logistics inlet");
                helper.assertTrue(PlayerTradeLogisticsEndpoints.controller(part.position(root,facing),state).equals(root),"Wrong rotated controller");
            }
            var id=packer.areaId();
            level.removeBlock(rods.getFirst(),false);
            helper.assertTrue(!packer.isAreaFormed() && !PlayerTradeAreaSavedData.get(level).contains(id),"Removed corner retained area");
            for(var pos:rods) level.removeBlock(pos,false);
            level.removeBlock(PlayerBioPackerBlock.Part.MAST.position(root,facing),false);
            helper.assertTrue(level.getBlockEntity(root)==null,"Mast teardown retained controller");
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=100)
    public static void liveSpeciesStockAggregatesVariantsAndDisconnectsSafely(GameTestHelper helper) {
        var level=helper.getLevel(); var root=helper.absolutePos(new BlockPos(12,1,10));
        var packer=packer(helper,root,Direction.NORTH); var rods=rods(helper,packer);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level,root)==PlayerTradeAreaFormationService.Result.SUCCESS,"Area did not form");
        var block=ModBlocks.PLAYER_TRADE_POINT.get(); var pos=helper.absolutePos(new BlockPos(3,1,3));
        var state=block.defaultBlockState().setValue(PlayerTradePointBlock.FACING,Direction.NORTH);
        level.setBlock(pos,state,Block.UPDATE_ALL); block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var core=(PlayerTradePointBlockEntity)level.getBlockEntity(pos);
        helper.assertTrue(core.setOwner(UUID.randomUUID(),"BioOwner"),"Core registration failed");
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(packer,core),"North inlet did not bind directly without receiver");
        var at=Vec3.atBottomCenterOf(packer.markerGroundPosition().east(2).south(2));
        var white=EntityType.SHEEP.create(level); var black=EntityType.SHEEP.create(level);
        white.setNoAi(true); black.setNoAi(true); black.setColor(DyeColor.BLACK); black.setAge(-24000); black.setHealth(3);
        white.setPos(at); black.setPos(at.add(1,0,0)); level.addFreshEntity(white); level.addFreshEntity(black);
        var chicken=EntityType.CHICKEN.create(level); chicken.setNoAi(true); chicken.setPos(at.add(0,0,1)); level.addFreshEntity(chicken);
        var bat=EntityType.BAT.create(level); bat.setNoAi(true); bat.setPos(at.add(1,0,1)); level.addFreshEntity(bat);
        var inventory=new PlayerTradeInventory(packer);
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
