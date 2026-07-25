package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cargoverse.main"))
            .icon(() -> new ItemStack(ModItems.BUY_TERMINAL.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModItems.BUY_TERMINAL.get());
                output.accept(ModItems.TRADE_POINT_TERMINAL.get());
                output.accept(ModItems.SELL_TERMINAL.get());
                output.accept(ModItems.SHIPPING_TERMINAL.get());
                output.accept(ModItems.SHOP_TERMINAL.get());
                output.accept(ModItems.SHIP_VELOCITY.get());
                output.accept(ModItems.CARGO_DOCKING_CONNECTOR.get());
                output.accept(ModItems.CARGO_DOCKING_PORT.get());
                output.accept(ModItems.CARGO_BLOCK_BLACK.get());
                output.accept(ModItems.CARGO_BLOCK_WHITE.get());
                output.accept(ModItems.CARGO_BLOCK_RED.get());
                output.accept(ModItems.CARGO_BLOCK_ORANGE.get());
                output.accept(ModItems.CARGO_BLOCK_YELLOW.get());
                output.accept(ModItems.CARGO_BLOCK_LIME.get());
                output.accept(ModItems.CARGO_BLOCK_GREEN.get());
                output.accept(ModItems.CARGO_BLOCK_BLUE.get());
                output.accept(ModItems.CARGO_BLOCK_LIGHT_BLUE.get());
                output.accept(ModItems.CARGO_MASS_PLACEHOLDER.get());
                output.accept(ModItems.BALLAST_BLOCK_MARKER.get());
                output.accept(ModItems.BALLAST_BLOCK_5KPS.get());
                output.accept(ModItems.BALLAST_BLOCK_10KPS.get());
                output.accept(ModItems.BALLAST_BLOCK_15KPS.get());
                output.accept(ModItems.BALLAST_BLOCK_20KPS.get());
                output.accept(ModItems.BALLAST_BLOCK_25KPS.get());
                ModBlocks.DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.MANUFACTURER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.MANUFACTURER_LETTER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.WARNING_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                output.accept(ModItems.CARGO_TYPE_DECAL_MARKER.get());
                output.accept(ModItems.AFFIX_DECAL_MARKER.get());
                output.accept(ModItems.CARGO_INFO.get());
            })
            .build());

    private ModCreativeTabs() {
    }
}


