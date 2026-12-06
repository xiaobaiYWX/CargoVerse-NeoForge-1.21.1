package cn.or15.cargoverse.client;

import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class CargoPerforatedPlateColors {
    private CargoPerforatedPlateColors() {
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        for (DyeColor color : DyeColor.values()) {
            event.register((state, level, pos, tintIndex) -> tintIndex == 0
                    ? color.getTextureDiffuseColor()
                    : 0xFFFFFFFF,
                ModBlocks.CARGO_PERFORATED_PLATES.get(color).get(),
                ModBlocks.CARGO_PERFORATED_SHELVES.get(color).get());
        }
    }

    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        for (DyeColor color : DyeColor.values()) {
            event.register((stack, tintIndex) -> tintIndex == 0
                    ? color.getTextureDiffuseColor()
                    : 0xFFFFFFFF,
                ModItems.CARGO_PERFORATED_PLATES.get(color).get(),
                ModItems.CARGO_PERFORATED_SHELVES.get(color).get());
        }
    }
}
