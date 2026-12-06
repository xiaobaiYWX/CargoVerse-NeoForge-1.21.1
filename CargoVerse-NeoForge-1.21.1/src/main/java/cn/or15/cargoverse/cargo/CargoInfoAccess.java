package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.world.entity.player.Player;

/** Shared PDA entry and destructive-action policy. Presentation does not grant permissions. */
public final class CargoInfoAccess {
    private CargoInfoAccess() {}

    public static boolean isHoldingPda(Player player) {
        return player != null && (player.getMainHandItem().is(ModItems.CARGO_INFORMATION_PDA.get())
            || player.getOffhandItem().is(ModItems.CARGO_INFORMATION_PDA.get()));
    }
    public static boolean canClear(java.util.UUID player,CargoContainerInstance asset) {
        return asset!=null&&asset.isActive()&&asset.ownerId().equals(player)&&asset.hasCargo()&&!asset.load().isQuarantined();
    }
}
