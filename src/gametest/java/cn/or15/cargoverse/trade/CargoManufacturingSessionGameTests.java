package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class CargoManufacturingSessionGameTests {
    private static final String EXPIRED = "message.cargoverse.cargo_manufacturing_platform.order_expired";

    @GameTest(template="rail_empty", timeoutTicks=20)
    public static void manufacturingConfirmationIsConnectionBoundAndSingleUse(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4,1,4));
        var platform = placePlatform(level,pos);
        var profile = new GameProfile(UUID.randomUUID(),"ManufactureSession");
        var player = new Viewer(level,profile);
        player.setPos(pos.getCenter());
        var old = CargoManufacturingOrderService.open(player,platform,"");
        var current = CargoManufacturingOrderService.open(player,platform,"");
        helper.assertTrue(old!=null && current!=null,"Valid platform did not open a preview");
        CargoManufacturingOrderService.confirm(player,pos,old);
        helper.assertTrue(EXPIRED.equals(player.message),"An old preview was accepted");
        var reconnect = new Viewer(level,profile);
        reconnect.setPos(pos.getCenter());
        CargoManufacturingOrderService.confirm(reconnect,pos,current);
        helper.assertTrue(EXPIRED.equals(reconnect.message),"A new connection reused the old player's confirmation");
        CargoManufacturingOrderService.confirm(player,pos,current);
        helper.assertTrue("message.cargoverse.trade_point.unbound".equals(player.message),
            "Rejected tokens consumed the current preview, or unbound manufacturing unexpectedly succeeded");
        CargoManufacturingOrderService.confirm(player,pos,current);
        helper.assertTrue(EXPIRED.equals(player.message),"Manufacturing confirmation was replayed");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=20)
    public static void platformReplacementSpectatorAndLogoutInvalidateManufacturing(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4,1,4));
        var platform = placePlatform(level,pos);
        var player = new Viewer(level,new GameProfile(UUID.randomUUID(),"ManufactureAccess"));
        player.setPos(pos.getCenter());
        var token = CargoManufacturingOrderService.open(player,platform,"");
        player.setGameMode(GameType.SPECTATOR);
        helper.assertTrue(CargoManufacturingOrderService.open(player,platform,"")==null,"Spectator opened manufacturing");
        CargoManufacturingOrderService.confirm(player,pos,token);
        helper.assertTrue(EXPIRED.equals(player.message),"Spectator confirmed manufacturing");
        player.setGameMode(GameType.SURVIVAL);
        token = CargoManufacturingOrderService.open(player,platform,"");
        CargoManufacturingOrderService.clearPlayerSession(new PlayerEvent.PlayerLoggedOutEvent(player));
        CargoManufacturingOrderService.confirm(player,pos,token);
        helper.assertTrue(EXPIRED.equals(player.message),"Logout retained manufacturing confirmation");
        token = CargoManufacturingOrderService.open(player,platform,"");
        level.removeBlockEntity(pos);
        var replacement = new CargoManufacturingPlatformBlockEntity(pos,level.getBlockState(pos));
        level.setBlockEntity(replacement);
        CargoManufacturingOrderService.confirm(player,pos,token);
        helper.assertTrue(EXPIRED.equals(player.message),"A replacement platform inherited the old confirmation");
        player.setPos(pos.getCenter().add(9,0,0));
        helper.assertTrue(CargoManufacturingOrderService.open(player,replacement,"")==null,"Remote player opened manufacturing");
        helper.succeed();
    }

    private static CargoManufacturingPlatformBlockEntity placePlatform(ServerLevel level,BlockPos pos) {
        var block = ModBlocks.CARGO_MANUFACTURING_PLATFORM.get();
        var state = block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);
        block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        return (CargoManufacturingPlatformBlockEntity)level.getBlockEntity(pos);
    }

    private static final class Viewer extends FakePlayer {
        String message;
        Viewer(ServerLevel level,GameProfile profile) { super(level,profile); setGameMode(GameType.SURVIVAL); }
        @Override public void displayClientMessage(Component value,boolean overlay) {
            message = value.getContents() instanceof TranslatableContents text ? text.getKey() : value.getString();
        }
    }
    private CargoManufacturingSessionGameTests() {}
}
