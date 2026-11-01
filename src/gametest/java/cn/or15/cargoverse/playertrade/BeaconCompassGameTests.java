package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class BeaconCompassGameTests {
    private static PlayerTradePointAuxiliaryBlockEntity place(GameTestHelper helper, BlockPos pos) {
        var block = ModBlocks.PLAYER_TRADE_BEACON.get();
        var state = block.defaultBlockState();
        helper.getLevel().setBlock(pos,state,Block.UPDATE_ALL);
        block.setPlacedBy(helper.getLevel(),pos,state,null,ItemStack.EMPTY);
        return (PlayerTradePointAuxiliaryBlockEntity)helper.getLevel().getBlockEntity(pos);
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var player = FakePlayerFactory.get(helper.getLevel(),new GameProfile(UUID.randomUUID(),"CompassTester"));
        player.setPos(Vec3.atCenterOf(pos));
        return player;
    }
    private static int compasses(ServerPlayer player) {
        int total=0;
        for (int i=0;i<player.getInventory().getContainerSize();i++)
            if (player.getInventory().getItem(i).is(Items.COMPASS)) total+=player.getInventory().getItem(i).getCount();
        return total;
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="beacon_compass_bind")
    public static void calibratesOneCompassWithVanillaTrackerAndReturnsItOnClose(GameTestHelper helper) {
        var tower = place(helper,helper.absolutePos(new BlockPos(4,1,4)));
        var player = player(helper,tower.getBlockPos());
        var menu = new PlayerTradeBeaconMenu(31,player.getInventory(),tower);
        helper.assertTrue(menu.stillValid(player) && menu.slots.size()==37,"Beacon menu not usable");
        helper.assertTrue(!menu.bindCompass(player),"Empty slot calibrated");
        helper.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.RECOVERY_COMPASS))
            && !menu.getSlot(0).mayPlace(new ItemStack(Items.STONE)) && menu.getSlot(0).getMaxStackSize()==1,
            "Slot admitted non-compass items or multiple compasses");
        var stack = new ItemStack(Items.COMPASS,4);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("North Star"));
        player.getInventory().setItem(9,stack);
        helper.assertTrue(!menu.quickMoveStack(player,1).isEmpty() && menu.getSlot(0).getItem().getCount()==1
            && player.getInventory().getItem(9).getCount()==3,"Shift-click did not move exactly one compass");
        helper.assertTrue(menu.bindCompass(player),"Valid compass failed to calibrate");
        var bound = menu.getSlot(0).getItem();
        var tracker = bound.get(DataComponents.LODESTONE_TRACKER);
        helper.assertTrue(tracker!=null && tracker.target().orElseThrow().equals(
            GlobalPos.of(helper.getLevel().dimension(),tower.getBlockPos())) && !tracker.tracked(),
            "Vanilla tracker does not target the beacon dimension/position");
        bound.getItem().inventoryTick(bound,helper.getLevel(),player,9,false);
        helper.assertTrue(tracker.equals(bound.get(DataComponents.LODESTONE_TRACKER))
            && bound.getHoverName().getString().equals("North Star"),"Vanilla tick cleared target or custom components were lost");
        helper.assertTrue(menu.saveName(player,"  Compass Harbor  ") && tower.markerName().equals("Compass Harbor"),
            "Explicit name save did not update the tower");
        var saved = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(!saved.contains("Items") && !saved.contains("Compass"),"Temporary item leaked into tower storage");
        menu.removed(player);
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty() && compasses(player)==4,"Closing lost or duplicated a compass");
        menu.removed(player);
        helper.assertTrue(compasses(player)==4,"Repeated removal duplicated an item");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="beacon_compass_cancel")
    public static void uncalibratedSlotAndCarriedStackAreReturnedWithoutSavingADraft(GameTestHelper helper) {
        var tower = place(helper,helper.absolutePos(new BlockPos(4,1,4)));
        var player = player(helper,tower.getBlockPos());
        String name = tower.markerName();
        var menu = new PlayerTradeBeaconMenu(32,player.getInventory(),tower);
        menu.getSlot(0).set(new ItemStack(Items.COMPASS));
        menu.setCarried(new ItemStack(Items.COMPASS));
        menu.removed(player);
        helper.assertTrue(compasses(player)==2 && menu.getCarried().isEmpty() && menu.getSlot(0).getItem().isEmpty(),
            "Slot/cursor compass was not returned exactly once");
        helper.assertTrue(tower.markerName().equals(name),"Closing implicitly changed broadcast name");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="beacon_compass_permissions")
    public static void managerRevocationAndUnbindingInvalidateTheSessionButStillReturnItsItem(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var tower = place(helper,setup.core().getBlockPos().east(4));
        var manager = player(helper,tower.getBlockPos());
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(tower, setup.core()),"Beacon did not bind to core");
        var denied = new PlayerTradeBeaconMenu(33,manager.getInventory(),tower);
        helper.assertTrue(!denied.stillValid(manager) && !denied.bindCompass(manager),"Visitor bypassed management access");
        setup.core().addManager(manager.getUUID(),"CompassTester");
        var menu = new PlayerTradeBeaconMenu(34,manager.getInventory(),tower);
        menu.getSlot(0).set(new ItemStack(Items.COMPASS));
        helper.assertTrue(menu.stillValid(manager),"Authorized manager could not open settings");
        setup.core().removeManager(manager.getUUID());
        helper.assertTrue(!menu.stillValid(manager) && !menu.bindCompass(manager) && !menu.saveName(manager,"Forbidden"),
            "Revoked manager kept mutation authority");
        menu.removed(manager);
        helper.assertTrue(compasses(manager)==1,"Permission loss lost the temporary compass");

        setup.core().addManager(manager.getUUID(),"CompassTester");
        var linked = new PlayerTradeBeaconMenu(35,manager.getInventory(),tower);
        linked.getSlot(0).set(new ItemStack(Items.COMPASS));
        tower.unbind();
        helper.assertTrue(!linked.stillValid(manager) && !linked.bindCompass(manager),
            "Binding change did not invalidate a previously bound session");
        linked.removed(manager);
        helper.assertTrue(compasses(manager)==2,"Unbinding lost the temporary compass");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="beacon_compass_destroy")
    public static void distanceAndDestructionRejectBindingAndClosingReturnsTheCompass(GameTestHelper helper) {
        var tower = place(helper,helper.absolutePos(new BlockPos(4,1,4)));
        var player = player(helper,tower.getBlockPos());
        var menu = new PlayerTradeBeaconMenu(36,player.getInventory(),tower);
        menu.getSlot(0).set(new ItemStack(Items.COMPASS));
        player.setPos(player.position().add(10,0,0));
        helper.assertTrue(!menu.stillValid(player) && !menu.bindCompass(player),"Distant player calibrated compass");
        player.setPos(Vec3.atCenterOf(tower.getBlockPos()));
        helper.getLevel().removeBlock(tower.getBlockPos(),false);
        helper.assertTrue(!menu.stillValid(player) && !menu.bindCompass(player),"Destroyed tower remained a valid target");
        menu.removed(player);
        helper.assertTrue(compasses(player)==1,"Destroyed tower swallowed temporary item");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="beacon_compass_full_inventory")
    public static void fullInventoryUsesVanillaReturnDropInsteadOfDeletingOrKeepingCompass(GameTestHelper helper) {
        var tower = place(helper,helper.absolutePos(new BlockPos(4,1,4)));
        // Use vanilla Player.drop without joining the modded login pipeline in a headless test.
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"CompassReturn"),
            net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = player(helper,tower.getBlockPos()).connection;
        player.setPos(Vec3.atCenterOf(tower.getBlockPos()).add(0,0,2));
        for (int i=0;i<36;i++) player.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        var menu = new PlayerTradeBeaconMenu(37,player.getInventory(),tower);
        menu.getSlot(0).set(new ItemStack(Items.COMPASS));
        helper.assertTrue(menu.bindCompass(player),"Binding failed with full player inventory");
        menu.removed(player);
        var drops = level.getEntitiesOfClass(ItemEntity.class,player.getBoundingBox().inflate(4),
            item -> item.getItem().is(Items.COMPASS));
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty()
            && drops.stream().mapToInt(item -> item.getItem().getCount()).sum()==1,
            "Full-inventory return deleted or duplicated a compass");
        helper.succeed();
    }
    private BeaconCompassGameTests() {}
}
