package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Personal reputation unlock for printing; written blueprints can be shared with other builders. */
public final class CargoManufacturingAccess {
    private CargoManufacturingAccess() {}

    public static boolean checkBlueprintPrintingReputation(
            ServerPlayer player, CargoManufacturingRecipes.Recipe recipe) {
        var requirement = recipe.requiredReputation();
        var manufacturer = CargoDataReloadListener.INSTANCE.get()
                .manufacturer(requirement.manufacturer()).orElse(null);
        if (manufacturer == null) return false;
        double points = PlayerShippingProfileSavedData.get(player.serverLevel())
                .manufacturerReputation(player.getUUID(), requirement.manufacturer());
        int current = manufacturer.reputation().levelFor(points).level();
        if (current >= requirement.level()) return true;
        player.displayClientMessage(Component.translatable(
                "message.cargoverse.manufacturing.reputation_locked",
                manufacturer.displayName().toComponent(), requirement.level(), current), true);
        return false;
    }
}
