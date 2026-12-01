package cn.or15.cargoverse.mixin.minecraft;

import cn.or15.cargoverse.registry.CreativeTabSections;
import cn.or15.cargoverse.registry.ModCreativeTabs;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<ItemPickerMenu> {
    @Unique private static final ResourceLocation CARGOVERSE_HEADER =
        ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/creative_tab/section_header.png");
    @Unique private static final int CARGOVERSE_COLUMNS = 9;
    @Unique private static final int CARGOVERSE_VISIBLE_ROWS = 5;
    @Unique private static final int CARGOVERSE_SLOT_PITCH = 18;

    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;
    @Unique private final Map<Integer, CreativeTabSections> cargoverse$headerRows = new HashMap<>();

    protected CreativeModeInventoryScreenMixin(ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @ModifyExpressionValue(method = "selectTab", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayItems()Ljava/util/Collection;"))
    private Collection<ItemStack> cargoverse$layoutSelectedTabItems(Collection<ItemStack> items) {
        return cargoverse$addSectionRows(items);
    }

    @ModifyArg(method = "refreshCurrentTabContents",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;addAll(Ljava/util/Collection;)Z"))
    private Collection<ItemStack> cargoverse$layoutRefreshedTabItems(Collection<ItemStack> items) {
        return cargoverse$addSectionRows(items);
    }

    @Unique
    private Collection<ItemStack> cargoverse$addSectionRows(Collection<ItemStack> items) {
        if (selectedTab != ModCreativeTabs.MAIN.get()) return items;

        Map<CreativeTabSections, List<ItemStack>> groups = new EnumMap<>(CreativeTabSections.class);
        List<ItemStack> unsectioned = new ArrayList<>();
        for (ItemStack stack : items) {
            CreativeTabSections section = CreativeTabSections.sectionOf(stack);
            if (section == null) unsectioned.add(stack);
            else groups.computeIfAbsent(section, key -> new ArrayList<>()).add(stack);
        }
        List<ItemStack> layout = new ArrayList<>();
        cargoverse$headerRows.clear();
        for (var group : groups.entrySet()) {
            cargoverse$headerRows.put(layout.size() / CARGOVERSE_COLUMNS, group.getKey());
            for (int column = 0; column < CARGOVERSE_COLUMNS; column++) layout.add(ItemStack.EMPTY);
            layout.addAll(group.getValue());
            while (layout.size() % CARGOVERSE_COLUMNS != 0) layout.add(ItemStack.EMPTY);
        }
        layout.addAll(unsectioned);
        return layout;
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void cargoverse$renderSectionHeaders(GuiGraphics graphics, float partialTick, int mouseX, int mouseY,
                                                  CallbackInfo ci) {
        if (selectedTab != ModCreativeTabs.MAIN.get()) return;
        int firstRow = cargoverse$firstVisibleRow();
        for (int row = 0; row < CARGOVERSE_VISIBLE_ROWS; row++) {
            var section = cargoverse$headerRows.get(firstRow + row);
            if (section == null) continue;
            int x = leftPos + 8;
            int y = topPos + 17 + row * CARGOVERSE_SLOT_PITCH;
            int width = CARGOVERSE_COLUMNS * CARGOVERSE_SLOT_PITCH;
            graphics.blit(CARGOVERSE_HEADER, x, y, 0, 0, width, CARGOVERSE_SLOT_PITCH,
                width, CARGOVERSE_SLOT_PITCH);
            graphics.drawString(font, section.title(), x + 7, y + 5, 0xFFF5E9D3);
        }
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (selectedTab == ModCreativeTabs.MAIN.get() && slot.index < CARGOVERSE_COLUMNS * CARGOVERSE_VISIBLE_ROWS
            && cargoverse$headerRows.containsKey(cargoverse$firstVisibleRow() + slot.index / CARGOVERSE_COLUMNS)) return;
        super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
    }

    @Unique
    private int cargoverse$firstVisibleRow() {
        return ((CreativeItemPickerMenuAccessor) menu).cargoverse$getRowIndexForScroll(scrollOffs);
    }
}
