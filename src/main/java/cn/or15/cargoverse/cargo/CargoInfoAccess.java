package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.world.entity.player.Player;

/** Shared client/server condition for the aimed-container HUD. Either hand is supported. */
public final class CargoInfoAccess {
    private CargoInfoAccess() {}

    public static boolean isHoldingPda(Player player) {
        return player != null && (player.getMainHandItem().is(ModItems.CARGO_INFORMATION_PDA.get())
            || player.getOffhandItem().is(ModItems.CARGO_INFORMATION_PDA.get()));
    }
}
