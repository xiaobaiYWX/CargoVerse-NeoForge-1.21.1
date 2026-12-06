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
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_beacon")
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
    @GameTest(template = "rail_empty", timeoutTicks = 25, batch = "beacon_compass_bind")
    public static void visitorCalibratesOneHeldCompass(GameTestHelper helper) {
        var tower = place(helper, helper.absolutePos(new BlockPos(4, 1, 4)));
        var player = player(helper, tower.getBlockPos());
        var stack = new ItemStack(Items.COMPASS, 4);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("North Star"));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(tower.getBlockPos().getCenter(), Direction.NORTH, tower.getBlockPos(), false);
        helper.assertTrue(tower.getBlockState().useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit)
            == net.minecraft.world.ItemInteractionResult.sidedSuccess(false), "Compass right-click was not handled");
        helper.assertTrue(stack.getCount() == 3 && stack.get(DataComponents.LODESTONE_TRACKER) == null
            && player.containerMenu == player.inventoryMenu, "Calibration changed the whole stack or opened a GUI");
        var bound = player.getInventory().items.stream()
            .filter(item -> item.has(DataComponents.LODESTONE_TRACKER)).findFirst().orElseThrow();
        var tracker = bound.get(DataComponents.LODESTONE_TRACKER);
        helper.assertTrue(bound.getCount() == 1 && tracker != null && tracker.target().orElseThrow().equals(
            GlobalPos.of(helper.getLevel().dimension(), tower.getBlockPos())) && !tracker.tracked(),
            "Calibrated compass has the wrong target");
        bound.getItem().inventoryTick(bound, helper.getLevel(), player, 1, false);
        helper.assertTrue(tracker.equals(bound.get(DataComponents.LODESTONE_TRACKER))
            && bound.getHoverName().getString().equals("North Star"), "Vanilla tick cleared the target or name");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 25, batch = "beacon_compass_permissions")
    public static void managementIsRestrictedButCompassCalibrationIsPublic(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var tower = place(helper, setup.core().getBlockPos().east(4));
        var guest = player(helper, tower.getBlockPos());
        helper.assertTrue(tower.bindTo(setup.core()), "Beacon did not bind");
        var menu = new PlayerTradeBeaconMenu(33, guest.getInventory(), tower);
        helper.assertTrue(!menu.stillValid(guest) && !menu.saveName(guest, "Forbidden"), "Visitor could rename the tower");
        guest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COMPASS));
        var hit = new BlockHitResult(tower.getBlockPos().getCenter(), Direction.NORTH, tower.getBlockPos(), false);
        tower.getBlockState().useWithoutItem(helper.getLevel(), guest, hit);
        helper.assertTrue(guest.getOffhandItem().has(DataComponents.LODESTONE_TRACKER), "Guest could not calibrate an offhand compass");
        setup.core().addManager(guest.getUUID(), "CompassTester");
        helper.assertTrue(menu.stillValid(guest) && menu.slots.isEmpty() && menu.saveName(guest, "Harbor"),
            "Authorized manager could not rename the tower");
        setup.core().removeManager(guest.getUUID());
        helper.assertTrue(!menu.stillValid(guest) && !menu.saveName(guest, "Forbidden"), "Revoked manager could still write");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 25, batch = "beacon_settings_entry")
    public static void emptyHandOpensSlotlessMenuForPlacer(GameTestHelper helper) {
        var level = helper.getLevel();
        var tower = place(helper, helper.absolutePos(new BlockPos(4, 1, 4)));
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level, new GameProfile(UUID.randomUUID(), "BeaconClick")) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
                java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> writer) {
                containerMenu = provider.createMenu(39, getInventory(), this);
                return java.util.OptionalInt.of(39);
            }
        };
        var pos = tower.getBlockPos();
        player.setPos(Vec3.atCenterOf(pos).add(0, 0, 2));
        var hit = new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false);
        tower.getBlockState().useWithoutItem(level, player, hit);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "An unowned legacy tower was open to any player");
        tower.recordPlacement(player.getUUID());
        tower.getBlockState().useWithoutItem(level, player, hit);
        helper.assertTrue(player.containerMenu instanceof PlayerTradeBeaconMenu menu && menu.slots.isEmpty(),
            "Right-click did not open the slotless management menu for the placer");
        helper.succeed();
    }

    private BeaconCompassGameTests() {}
}
