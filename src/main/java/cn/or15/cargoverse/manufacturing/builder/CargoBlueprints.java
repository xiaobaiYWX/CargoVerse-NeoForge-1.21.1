package cn.or15.cargoverse.manufacturing.builder;

import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "cargoverse")
public final class CargoBlueprints {
    public static ItemStack blank() {
        return new ItemStack(cn.or15.cargoverse.registry.ModItems.CARGO_BLUEPRINT.get());
    }

    public static boolean isBlank(ItemStack stack) {
        return stack.is(cn.or15.cargoverse.registry.ModItems.CARGO_BLUEPRINT.get())
                && !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .contains("Recipe");
    }

    public static ItemStack create(String id) {
        var stack = new ItemStack(cn.or15.cargoverse.registry.ModItems.CARGO_BLUEPRINT.get());
        var tag = new CompoundTag();
        tag.putString("Recipe", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.cargoverse.cargo_blueprint.named", displayName(id)));
        return stack;
    }

    private static String displayName(String id) {
        var recipe = CargoManufacturingRecipes.INSTANCE.get(ResourceLocation.tryParse(id));
        if (recipe == null) return id;
        return cn.or15.cargoverse.trade.CargoContainerOfferService.resolve(
                        recipe.container().toString())
                .map(offer -> offer.container().displayName())
                .orElse(id);
    }

    public static ResourceLocation recipe(ItemStack stack) {
        return stack.is(cn.or15.cargoverse.registry.ModItems.CARGO_BLUEPRINT.get())
                ? ResourceLocation.tryParse(
                        stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                                .copyTag()
                                .getString("Recipe"))
                : null;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher()
                .register(
                        Commands.literal("cargoverse_builder")
                                .requires(s -> s.hasPermission(2))
                                .then(
                                        Commands.literal("blueprint")
                                                .then(
                                                        Commands.argument(
                                                                        "recipe",
                                                                        ResourceLocationArgument
                                                                                .id())
                                                                .suggests(
                                                                        (c, b) ->
                                                                                net.minecraft
                                                                                        .commands
                                                                                        .SharedSuggestionProvider
                                                                                        .suggestResource(
                                                                                                CargoManufacturingRecipes
                                                                                                        .INSTANCE
                                                                                                        .ids(),
                                                                                                b))
                                                                .executes(
                                                                        c -> {
                                                                            var id =
                                                                                    ResourceLocationArgument
                                                                                            .getId(
                                                                                                    c,
                                                                                                    "recipe");
                                                                            if (CargoManufacturingRecipes
                                                                                            .INSTANCE
                                                                                            .get(id)
                                                                                    == null)
                                                                                return 0;
                                                                            var p =
                                                                                    c.getSource()
                                                                                            .getPlayerOrException();
                                                                            var item =
                                                                                    create(
                                                                                            id
                                                                                                    .toString());
                                                                            if (!p.getInventory()
                                                                                    .add(item))
                                                                                p.drop(item, false);
                                                                            return 1;
                                                                        }))));
    }
}
