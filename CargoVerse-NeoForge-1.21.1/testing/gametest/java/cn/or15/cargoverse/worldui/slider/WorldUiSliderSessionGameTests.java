package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.worldui.*;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class WorldUiSliderSessionGameTests {
    private static final ResourceLocation DEFINITION=ResourceLocation.parse("cargoverse:session_fixture");
    private static final WorldUiSliderInstance SLIDER=WorldUiSliderComponents.HORIZONTAL.instance("value",16,0,10,1);

    @GameTest(template="rail_empty", timeoutTicks=30, batch="slider_session_identity")
    public static void sliderCannotRetargetAReplacementOrAReconnectedPlayer(GameTestHelper h) {
        var controller=place(h); var player=player(h,controller);
        long token=begin(player,controller);h.assertTrue(token!=0,"Slider did not start");
        var reconnect=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),player.getGameProfile(),ClientInformation.createDefault());
        reconnect.connection=player.connection;reconnect.setPos(player.position());reconnect.setId(player.getId());
        WorldUiSliderSessionService.update(reconnect,token,1,true);
        h.assertTrue(controller.value==2,"Reconnect inherited the old slider token");
        long fresh=begin(reconnect,controller);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
        WorldUiSliderSessionService.update(reconnect,fresh,.7,true);
        h.assertTrue(controller.value==7,"Old logout removed the new connection's session");
        token=begin(reconnect,controller);
        controller.setRemoved();
        var replacement=new Controller(controller.getBlockPos());h.getLevel().setBlockEntity(replacement);
        WorldUiSliderSessionService.update(reconnect,token,1,true);
        h.assertTrue(replacement.value==2,"Old slider changed the replacement controller");
        fresh=begin(reconnect,replacement);
        WorldUiSliderSessionService.update(reconnect,fresh,.6,true);
        WorldUiSliderSessionService.update(reconnect,fresh,1,true);
        h.assertTrue(replacement.value==6,"Finished slider token could be replayed");
        h.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=60, batch="slider_session_lifetime")
    public static void dimensionChangesAndIdleTimeoutDiscardSliderChanges(GameTestHelper h) {
        var controller=place(h);var player=player(h,controller);
        long token=begin(player,controller);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(player,Level.OVERWORLD,Level.NETHER));
        WorldUiSliderSessionService.update(player,token,1,true);
        h.assertTrue(controller.value==2,"Dimension change kept a usable slider");
        long idle=begin(player,controller);
        h.runAfterDelay(41,()->{
            WorldUiSliderSessionService.update(player,idle,1,true);
            h.assertTrue(controller.value==2,"Idle slider changed its controller after expiry");
            h.succeed();
        });
    }

    private static long begin(ServerPlayer player,Controller controller) {
        return WorldUiSliderSessionService.begin(player,DEFINITION,Controller.class,SLIDER,c->c.value,
            (p,c,value)->{c.value=value;return true;},controller);
    }
    private static Controller place(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(3,1,3));h.getLevel().setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
        var controller=new Controller(pos);h.getLevel().setBlockEntity(controller);return controller;
    }
    private static ServerPlayer player(GameTestHelper h,Controller controller) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"SliderSession"));
        player.setPos(Vec3.atCenterOf(controller.getBlockPos()));return player;
    }
    /** Test-only controller on a server chest slot, which has no server ticker. */
    private static final class Controller extends BlockEntity implements WorldUiController {
        double value=2;
        Controller(BlockPos pos) { super(BlockEntityType.CHEST,pos,Blocks.CHEST.defaultBlockState()); }
        @Override public boolean isWorldUiStructureValid() { return !isRemoved(); }
        @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
            var anchor=new SurfaceAnchor(worldPosition,"value",Vec3.ZERO,new Vec3(1,0,0),new Vec3(0,-1,0),new Vec3(0,0,1),
                1,1,16,40,Direction.SOUTH);
            return new WorldUiTargetSnapshot(worldPosition,DEFINITION,0,List.of(anchor));
        }
    }
    private WorldUiSliderSessionGameTests() {}
}
