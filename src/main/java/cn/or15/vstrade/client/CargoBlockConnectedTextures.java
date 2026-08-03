package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.registry.ModBlocks;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class CargoBlockConnectedTextures {
    private static final Entry[] ENTRIES = {
        entry(ModBlocks.CARGO_BLOCK_BLACK, "cargo_block_black"),
        entry(ModBlocks.CARGO_BLOCK_WHITE, "cargo_block_white"),
        entry(ModBlocks.CARGO_BLOCK_RED, "cargo_block_red"),
        entry(ModBlocks.CARGO_BLOCK_ORANGE, "cargo_block_orange"),
        entry(ModBlocks.CARGO_BLOCK_YELLOW, "cargo_block_yellow"),
        entry(ModBlocks.CARGO_BLOCK_LIME, "cargo_block_lime"),
        entry(ModBlocks.CARGO_BLOCK_GREEN, "cargo_block_green"),
        entry(ModBlocks.CARGO_BLOCK_BLUE, "cargo_block_blue"),
        entry(ModBlocks.CARGO_BLOCK_LIGHT_BLUE, "cargo_block_light_blue")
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

    private static Entry entry(DeferredHolder<Block, Block> block, String textureName) {
        String texturePath = "block/" + textureName + "/" + textureName;
        CTSpriteShiftEntry shift = CTSpriteShifter.getCT(
            AllCTTypes.OMNIDIRECTIONAL,
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, texturePath),
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, texturePath + "_connected")
        );
        return new Entry(block, shift);
    }

    private record Entry(DeferredHolder<Block, Block> block, CTSpriteShiftEntry shift) {
    }
}
