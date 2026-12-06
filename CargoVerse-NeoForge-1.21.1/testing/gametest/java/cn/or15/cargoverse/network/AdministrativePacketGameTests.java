package cn.or15.cargoverse.network;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class AdministrativePacketGameTests {
    @GameTest(template="rail_empty", timeoutTicks=20)
    public static void administrativeEditsRequireLivePermissionReachAndLoadedChunk(GameTestHelper helper) {
        var level=helper.getLevel();
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"AdminPacketTest"));
        var admins=CargoVerseAdminModeSavedData.get(level);
        var pos=helper.absolutePos(new BlockPos(1,1,1));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos));
        helper.assertTrue(!ServerPacketValidation.canEditAdministrativeBlock(player,pos),"Non-admin was accepted");
        admins.setEnabled(player.getUUID(),true);
        try {
            player.setPos(Vec3.atCenterOf(pos).add(8,0,0));
            helper.assertTrue(ServerPacketValidation.canEditAdministrativeBlock(player,pos),"Eight-block boundary was excluded");
            player.setPos(Vec3.atCenterOf(pos).add(8.01,0,0));
            helper.assertTrue(!ServerPacketValidation.canEditAdministrativeBlock(player,pos),"Remote edit was accepted");
            player.setPos(Vec3.atCenterOf(pos));
            player.setGameMode(GameType.SPECTATOR);
            helper.assertTrue(!ServerPacketValidation.canEditAdministrativeBlock(player,pos),"Spectator edit was accepted");
            player.setGameMode(GameType.SURVIVAL);
            var unloaded=pos.offset(16000,0,16000);
            int chunkX=unloaded.getX()>>4,chunkZ=unloaded.getZ()>>4;
            helper.assertTrue(!level.hasChunk(chunkX,chunkZ),"Expected an unloaded fixture location");
            player.setPos(Vec3.atCenterOf(unloaded));
            helper.assertTrue(!ServerPacketValidation.canEditAdministrativeBlock(player,unloaded)
                && !level.hasChunk(chunkX,chunkZ),"Edit validation force-loaded a chunk");
            player.setPos(Vec3.atCenterOf(pos));
            admins.setEnabled(player.getUUID(),false);
            helper.assertTrue(!ServerPacketValidation.canEditAdministrativeBlock(player,pos),"Revoked permission remained usable");
        } finally { admins.setEnabled(player.getUUID(),false); }
        helper.succeed();
    }
    private AdministrativePacketGameTests() {}
}
