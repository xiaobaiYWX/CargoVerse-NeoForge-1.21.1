
package cn.or15.cargoverse.playertrade;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class LocalPlayerPermissionGameTests {
    @GameTest(template="rail_empty",timeoutTicks=30,batch="local_player_permissions")
    public static void unknownNamesAndUnrecordedUuidsCannotGainManagementAccess(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var core = setup.core();
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level,new GameProfile(core.ownerId(),"LocalOwner"));
        owner.setPos(Vec3.atCenterOf(core.getBlockPos()));
        var unknown = new GameProfile(UUID.randomUUID(),"CachedOnly");
        // Dedicated GameTestServer has no profile cache; normal servers may retain old lookup artifacts.
        if (level.getServer().getProfileCache()!=null) level.getServer().getProfileCache().add(unknown);
        PlayerTradePermissionService.add(owner,core,unknown.getName());
        PlayerTradePermissionService.add(owner,core,unknown.getId().toString());
        PlayerTradePermissionService.add(owner,core,"xyzNotAPlayer");
        helper.assertTrue(core.managerSnapshot().isEmpty(),"Authorization accepted an unrecorded name or cache artifact");
        helper.succeed();
    }
    private LocalPlayerPermissionGameTests() {}
}
