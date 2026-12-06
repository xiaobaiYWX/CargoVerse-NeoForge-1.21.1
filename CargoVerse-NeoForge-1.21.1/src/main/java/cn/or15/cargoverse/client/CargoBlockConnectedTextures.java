package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class CargoBlockConnectedTextures {
    private static final Entry[] ENTRIES = {
        entry(ModBlocks.CARGO_BLOCK_WHITE, ModItems.CARGO_BLOCK_WHITE, DyeColor.WHITE),
        entry(ModBlocks.CARGO_BLOCK_ORANGE, ModItems.CARGO_BLOCK_ORANGE, DyeColor.ORANGE),
        entry(ModBlocks.CARGO_BLOCK_MAGENTA, ModItems.CARGO_BLOCK_MAGENTA, DyeColor.MAGENTA),
        entry(ModBlocks.CARGO_BLOCK_LIGHT_BLUE, ModItems.CARGO_BLOCK_LIGHT_BLUE, DyeColor.LIGHT_BLUE),
        entry(ModBlocks.CARGO_BLOCK_YELLOW, ModItems.CARGO_BLOCK_YELLOW, DyeColor.YELLOW),
        entry(ModBlocks.CARGO_BLOCK_LIME, ModItems.CARGO_BLOCK_LIME, DyeColor.LIME),
        entry(ModBlocks.CARGO_BLOCK_PINK, ModItems.CARGO_BLOCK_PINK, DyeColor.PINK),
        entry(ModBlocks.CARGO_BLOCK_GRAY, ModItems.CARGO_BLOCK_GRAY, DyeColor.GRAY),
        entry(ModBlocks.CARGO_BLOCK_LIGHT_GRAY, ModItems.CARGO_BLOCK_LIGHT_GRAY, DyeColor.LIGHT_GRAY),
        entry(ModBlocks.CARGO_BLOCK_CYAN, ModItems.CARGO_BLOCK_CYAN, DyeColor.CYAN),
        entry(ModBlocks.CARGO_BLOCK_PURPLE, ModItems.CARGO_BLOCK_PURPLE, DyeColor.PURPLE),
        entry(ModBlocks.CARGO_BLOCK_BLUE, ModItems.CARGO_BLOCK_BLUE, DyeColor.BLUE),
        entry(ModBlocks.CARGO_BLOCK_BROWN, ModItems.CARGO_BLOCK_BROWN, DyeColor.BROWN),
        entry(ModBlocks.CARGO_BLOCK_GREEN, ModItems.CARGO_BLOCK_GREEN, DyeColor.GREEN),
        entry(ModBlocks.CARGO_BLOCK_RED, ModItems.CARGO_BLOCK_RED, DyeColor.RED),
        entry(ModBlocks.CARGO_BLOCK_BLACK, ModItems.CARGO_BLOCK_BLACK, DyeColor.BLACK)
    };

    private CargoBlockConnectedTextures() {
    }

    public static void replaceBakedModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();

        for (Entry entry : ENTRIES) {
            ResourceLocation blockId = entry.block().getId();
            SimpleCTBehaviour behaviour = new SimpleCTBehaviour(entry.shift());

            for (BlockState state : entry.block().get().getStateDefinition().getPossibleStates()) {
                ModelResourceLocation modelLocation = BlockModelShaper.stateToModelLocation(blockId, state);
                BakedModel original = models.get(modelLocation);
                if (original != null) {
                    models.put(modelLocation, new CTModel(original, behaviour));
                }
            }
        }
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        for (Entry entry : ENTRIES) {
            event.register((state, level, pos, tintIndex) -> tintIndex == 0
                ? entry.color().getTextureDiffuseColor()
                : 0xFFFFFFFF, entry.block().get());
        }
    }

    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        for (Entry entry : ENTRIES) {
            event.register((stack, tintIndex) -> tintIndex == 0
                ? entry.color().getTextureDiffuseColor()
                : 0xFFFFFFFF, entry.item().get());
        }
    }

    private static Entry entry(DeferredHolder<Block, Block> block, DeferredHolder<Item, Item> item, DyeColor color) {
        String texturePath = "block/cargo_block/cargo_block";
        CTSpriteShiftEntry shift = CTSpriteShifter.getCT(
            AllCTTypes.OMNIDIRECTIONAL,
            ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, texturePath),
            ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, texturePath + "_connected")
        );
        return new Entry(block, item, color, shift);
    }

    private record Entry(DeferredHolder<Block, Block> block, DeferredHolder<Item, Item> item,
                         DyeColor color, CTSpriteShiftEntry shift) {
    }
}
