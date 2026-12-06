package cn.or15.cargoverse.client.handbook;

import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Links address an item's current Ponder catalogue, including data-driven assembly scenes. */
final class HandbookPonderLinks {
    private HandbookPonderLinks() { }

    static boolean available(ResourceLocation item) {
        return BuiltInRegistries.ITEM.containsKey(item) && PonderIndex.getSceneAccess().doScenesExistForId(item);
    }

    static Component tooltip(ResourceLocation item) {
        return Component.translatable(HandbookCategory.LANGUAGE_PREFIX
            + (available(item) ? "open_ponder" : "missing_ponder"),
            BuiltInRegistries.ITEM.containsKey(item)
                ? BuiltInRegistries.ITEM.get(item).getDescription() : Component.literal(item.toString()));
    }

    static void open(ResourceLocation item) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !available(item)) return;
        ScreenOpener.open(minecraft.screen, PonderUI.of(item));
    }
}
