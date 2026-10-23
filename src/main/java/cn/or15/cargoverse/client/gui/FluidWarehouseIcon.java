package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Fluid identifiers are resolved as fluids, never as similarly named item IDs. */
public final class FluidWarehouseIcon {
    public static FluidStack sample(String key) {
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key)==cn.or15.cargoverse.cargo.content.CargoKind.LIQUID) key=cn.or15.cargoverse.cargo.content.CargoSelectors.fluidId(key).toString();
        int separator = key.indexOf("/variant/");
        var id = ResourceLocation.tryParse(separator < 0 ? key : key.substring(0, separator));
        var fluid = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, 1000);
    }
    public static void render(GuiGraphics graphics, String key, int x, int y, int size) {
        var fluid = sample(key);
        if (fluid.isEmpty()) return;
        var extension = IClientFluidTypeExtensions.of(fluid.getFluid());
        var texture = extension.getStillTexture(fluid);
        if (texture == null) return;
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        int tint = extension.getTintColor(fluid);
        graphics.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
            (tint & 255) / 255f, (tint >>> 24) / 255f);
        graphics.blit(x, y, 0, size, size, sprite);
        graphics.setColor(1, 1, 1, 1);
    }
    public static IconMonitor.Icon monitorIcon(String key) {
        var fluid = sample(key);
        return IconMonitor.Icon.content(new cn.or15.cargoverse.client.gui.instrument.MonitorIconSource.Fluid(fluid));
    }
    private FluidWarehouseIcon() {}
}
