package cn.or15.cargoverse.client.renderer;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Client-only bridge selecting the portable tank's dynamic item renderer. */
public final class PortableTankItemClientExtensions
    implements IClientItemExtensions {
    private final BlockEntityWithoutLevelRenderer renderer =
        new PortableTankItemRenderer();

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        return this.renderer;
    }
}
