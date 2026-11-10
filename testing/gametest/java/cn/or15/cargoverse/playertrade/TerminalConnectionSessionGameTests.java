package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.terminalconnection.TerminalConnectionSessionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class TerminalConnectionSessionGameTests {
    @GameTest(template="rail_empty",timeoutTicks=30,batch="terminal_selection_lifetime")
    public static void toolSelectionBelongsToConnectionAndOriginalController(GameTestHelper h) {
        var core=PlayerTradeVaultGameTests.setup(h).core();var level=h.getLevel();
        var owner=FakePlayerFactory.get(level,new GameProfile(core.ownerId(),"ToolSession"));
        owner.setPos(Vec3.atCenterOf(core.getBlockPos()));owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
            new ItemStack(ModItems.TERMINAL_CONNECTION_TOOL.get()));
        TerminalConnectionSessionService.selectPlayer(owner,core);
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(owner)==core,"Owner could not select core");
        var reconnect=new ServerPlayer(level.getServer(),level,owner.getGameProfile(),ClientInformation.createDefault());
        reconnect.connection=owner.connection;reconnect.setPos(owner.position());
        reconnect.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,owner.getMainHandItem().copy());
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(reconnect)==null,"Reconnect inherited old tool selection");
        TerminalConnectionSessionService.selectPlayer(reconnect,core);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(reconnect)==core,"Old logout removed fresh tool selection");
        reconnect.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(reconnect)==null,"Putting away the tool kept selection usable");
        reconnect.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(ModItems.TERMINAL_CONNECTION_TOOL.get()));
        TerminalConnectionSessionService.selectPlayer(reconnect,core);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(reconnect,Level.OVERWORLD,Level.NETHER));
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(reconnect)==null,"Dimension change kept selection usable");
        TerminalConnectionSessionService.selectPlayer(reconnect,core);
        var replacement=BlockEntity.loadStatic(core.getBlockPos(),core.getBlockState(),core.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
        h.assertTrue(replacement instanceof PlayerTradePointBlockEntity,"Fixture core did not decode");
        core.setRemoved();level.setBlockEntity(replacement);
        h.assertTrue(TerminalConnectionSessionService.selectedPlayerCore(reconnect)==null,"Selection retargeted a replacement core");
        h.succeed();
    }
    private TerminalConnectionSessionGameTests() {}
}
