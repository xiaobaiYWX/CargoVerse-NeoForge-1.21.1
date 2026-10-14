package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.system.CargoVerseSystems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cargoverse.main"))
            .icon(() -> new ItemStack(ModItems.CARGO_MANUFACTURING_PLATFORM.get()))
            .displayItems((parameters, output) ->
                CargoVerseSystems.addCreativeItems(output))
            .build());

    private ModCreativeTabs() {
    }
}


