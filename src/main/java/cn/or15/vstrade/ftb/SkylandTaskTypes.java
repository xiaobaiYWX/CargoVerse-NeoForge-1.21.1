package cn.or15.vstrade.ftb;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import cn.or15.vstrade.ftb.task.ShipCargoResetTask;
import cn.or15.vstrade.ftb.task.ShipDeliveryTask;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class SkylandTaskTypes {
    public static TaskType SHIP_DELIVERY;
    public static TaskType SHIP_CARGO_SPAWN;
    public static TaskType SHIP_CARGO_RESET;

    private SkylandTaskTypes() {
    }

    public static void init() {
        if (SHIP_DELIVERY != null) {
            return;
        }

        SHIP_CARGO_SPAWN = TaskTypes.register(
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "ship_cargo_spawn"),
            ShipCargoSpawnTask::new,
            () -> Icon.getIcon("minecraft:textures/item/chest.png")
        ).setDisplayName(Component.translatable("ftbquests.task.create_cargoverse.ship_cargo_spawn"));

        SHIP_CARGO_RESET = TaskTypes.register(
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "ship_cargo_reset"),
            ShipCargoResetTask::new,
            () -> Icon.getIcon("minecraft:textures/item/barrier.png")
        ).setDisplayName(Component.translatable("ftbquests.task.create_cargoverse.ship_cargo_reset"));

        SHIP_DELIVERY = TaskTypes.register(
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "ship_delivery"),
            ShipDeliveryTask::new,
            () -> Icon.getIcon("minecraft:textures/item/chest_minecart.png")
        ).setDisplayName(Component.translatable("ftbquests.task.create_cargoverse.ship_delivery"));
    }
}


