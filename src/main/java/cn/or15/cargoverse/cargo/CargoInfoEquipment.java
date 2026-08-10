package cn.or15.cargoverse.cargo;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

public final class CargoInfoEquipment {
    private static final Set<ResourceLocation> SUPPORTED_GOGGLES = Set.of(
        ResourceLocation.fromNamespaceAndPath("aeronautics", "aviators_goggles"),
        ResourceLocation.fromNamespaceAndPath("create", "goggles")
    );

    private CargoInfoEquipment() {
    }

    public static boolean isEquipped(Player player) {
        if (player == null) return false;
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && SUPPORTED_GOGGLES.contains(BuiltInRegistries.ITEM.getKey(head.getItem()));
    }
}
