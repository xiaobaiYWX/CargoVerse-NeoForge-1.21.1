package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.registry.ModItems;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("cargoverse_inspection")
@PrefixGameTestTemplate(false)
public final class CargoInfoGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void hudRequiresPdaInEitherHandNotHandbookOrInventory(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(),
            new GameProfile(UUID.randomUUID(), "CargoHud"));
        var profile = new ItemStack(ModItems.CARGO_INFORMATION_PDA.get());
        helper.assertTrue(!CargoInfoAccess.isHoldingPda(null)
            && !CargoInfoAccess.isHoldingPda(player), "Empty hands enabled cargo HUD");
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
        player.getInventory().setItem(9, profile.copy());
        helper.assertTrue(!CargoInfoAccess.isHoldingPda(player),
            "Worn goggles or an inventory-only profile enabled cargo HUD");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PLAYER_SHIPPING_PROFILE.get()));
        helper.assertTrue(!CargoInfoAccess.isHoldingPda(player), "Handbook still enabled PDA HUD");
        player.setItemInHand(InteractionHand.MAIN_HAND, profile.copy());
        helper.assertTrue(CargoInfoAccess.isHoldingPda(player), "Main-hand PDA was ignored");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(!CargoInfoAccess.isHoldingPda(player), "Switching items kept cargo HUD enabled");
        player.setItemInHand(InteractionHand.OFF_HAND, profile.copy());
        helper.assertTrue(CargoInfoAccess.isHoldingPda(player), "Offhand PDA was ignored");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.assertTrue(!CargoInfoAccess.isHoldingPda(player), "Removing offhand profile kept cargo HUD enabled");
        helper.succeed();
    }
}
