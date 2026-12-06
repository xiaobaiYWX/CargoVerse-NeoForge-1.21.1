package cn.or15.cargoverse.dev;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.InstrumentTestBlock;
import cn.or15.cargoverse.block.VehicleInstrumentTestBlock;
import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import cn.or15.cargoverse.blockentity.VehicleInstrumentTestBlockEntity;
import cn.or15.cargoverse.worldui.test.InstrumentTestWorldUi;
import cn.or15.cargoverse.worldui.test.VehicleInstrumentTestWorldUi;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID)
public final class DevFixtures {
    private static final ResourceLocation INSTRUMENT = id("instrument_test_block");
    private static final ResourceLocation VEHICLE = id("vehicle_instrument_test_block");
    private static final ResourceLocation CARGO = id("transport_test_cargo");
    private static final ResourceLocation INSTRUMENT_ENTITY = id("instrument_test");
    private static final ResourceLocation VEHICLE_ENTITY = id("vehicle_instrument_test");

    public static final DeferredHolder<Block, Block> INSTRUMENT_TEST_BLOCK = DeferredHolder.create(Registries.BLOCK, INSTRUMENT);
    private static final DeferredHolder<Block, Block> VEHICLE_TEST_BLOCK = DeferredHolder.create(Registries.BLOCK, VEHICLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InstrumentTestBlockEntity>> INSTRUMENT_TEST =
        DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE, INSTRUMENT_ENTITY);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VehicleInstrumentTestBlockEntity>> VEHICLE_INSTRUMENT_TEST =
        DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE, VEHICLE_ENTITY);
    private static final DeferredHolder<Item, Item> INSTRUMENT_ITEM = DeferredHolder.create(Registries.ITEM, INSTRUMENT);
    private static final DeferredHolder<Item, Item> VEHICLE_ITEM = DeferredHolder.create(Registries.ITEM, VEHICLE);
    private static final DeferredHolder<Item, Item> CARGO_ITEM = DeferredHolder.create(Registries.ITEM, CARGO);

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, INSTRUMENT, InstrumentTestBlock::new);
        event.register(Registries.BLOCK, VEHICLE, VehicleInstrumentTestBlock::new);
        event.register(Registries.ITEM, INSTRUMENT, () -> new BlockItem(INSTRUMENT_TEST_BLOCK.get(), new Item.Properties()));
        event.register(Registries.ITEM, VEHICLE, () -> new BlockItem(VEHICLE_TEST_BLOCK.get(), new Item.Properties()));
        event.register(Registries.ITEM, CARGO, () -> new Item(new Item.Properties()));
        event.register(Registries.BLOCK_ENTITY_TYPE, INSTRUMENT_ENTITY,
            () -> BlockEntityType.Builder.of(InstrumentTestBlockEntity::new, INSTRUMENT_TEST_BLOCK.get()).build(null));
        event.register(Registries.BLOCK_ENTITY_TYPE, VEHICLE_ENTITY,
            () -> BlockEntityType.Builder.of(VehicleInstrumentTestBlockEntity::new, VEHICLE_TEST_BLOCK.get()).build(null));
        event.register(Registries.CREATIVE_MODE_TAB, id("dev_fixtures"), () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cargoverse.dev_fixtures"))
            .icon(() -> new ItemStack(INSTRUMENT_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(INSTRUMENT_ITEM.get());
                output.accept(VEHICLE_ITEM.get());
                output.accept(CARGO_ITEM.get());
            }).build());
    }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            InstrumentTestWorldUi.bootstrap();
            VehicleInstrumentTestWorldUi.bootstrap();
        });
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private DevFixtures() {}
}
