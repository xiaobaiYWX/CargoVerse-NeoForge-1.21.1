package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.ForgeRegistries;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<Item> CARGO_SPAWNER =
        ITEMS.register("cargo_spawner", () -> new BlockItem(ModBlocks.CARGO_SPAWNER.get(), new Item.Properties()));

    public static final RegistryObject<Item> SHIP_IDENTIFIER =
        ITEMS.register("ship_identifier", () -> new BlockItem(ModBlocks.SHIP_IDENTIFIER.get(), new Item.Properties()));

    public static final RegistryObject<Item> SHIP_VELOCITY =
        ITEMS.register("ship_velocity", () -> new BlockItem(ModBlocks.SHIP_VELOCITY.get(), new Item.Properties()));

    public static final RegistryObject<Item> SHIP_CONNECTOR =
        ITEMS.register("ship_connector", () -> new BlockItem(ModBlocks.SHIP_CONNECTOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> CARGO_CONNECTOR =
        ITEMS.register("cargo_connector", () -> new BlockItem(ModBlocks.CARGO_CONNECTOR.get(), new Item.Properties()));

    private ModItems() {
    }
}
