package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.fluid.PortableTankItemFluidHandler;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ModCapabilities {
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModBlockEntities.PORTABLE_TANK.get(),
            (blockEntity, side) -> side == Direction.DOWN
                ? blockEntity.tank()
                : null);
        event.registerItem(Capabilities.FluidHandler.ITEM,
            (stack, context) -> new PortableTankItemFluidHandler(stack),
            ModItems.PORTABLE_TANK.get());
    }

    private ModCapabilities() {
    }
}
