package cn.or15.cargoverse.manufacturing.builder;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.items.wrapper.*;

@EventBusSubscriber(modid = "cargoverse", bus = EventBusSubscriber.Bus.MOD)
public final class CargoBuilderCapabilities {
    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                cn.or15.cargoverse.registry.ModBlockEntities.CARGO_BUILDER.get(),
                (be, side) -> new RangedWrapper(new InvWrapper(be.inputs), 1, 37));
    }
}
