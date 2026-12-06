package cn.or15.cargoverse.mixin.minecraft;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemPickerMenu.class)
public interface CreativeItemPickerMenuAccessor {
    @Invoker("getRowIndexForScroll")
    int cargoverse$getRowIndexForScroll(float scrollOffs);
}
