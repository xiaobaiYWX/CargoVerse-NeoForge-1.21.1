package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.registry.ModBlocks;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

public final class CargoBlockConnectedTextures {
    private static final CTSpriteShiftEntry CARGO_BLOCK_BLACK = CTSpriteShifter.getCT(
        AllCTTypes.OMNIDIRECTIONAL,
        ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "block/cargo_block_black"),
        ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "block/cargo_block_black_connected")
    );

    private CargoBlockConnectedTextures() {
    }

    public static void register() {
        registerCasing(ModBlocks.CARGO_BLOCK_BLACK.get(), CARGO_BLOCK_BLACK);
    }

    private static void registerCasing(Block block, CTSpriteShiftEntry shift) {
        CreateClient.CASING_CONNECTIVITY.makeCasing(block, shift);
        CreateClient.MODEL_SWAPPER.getCustomBlockModels()
            .register(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "cargo_block_black"),
                original -> new CTModel(original, new EncasedCTBehaviour(shift)));
    }
}
