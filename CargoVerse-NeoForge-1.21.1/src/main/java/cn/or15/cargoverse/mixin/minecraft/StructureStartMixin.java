package cn.or15.cargoverse.mixin.minecraft;

import cn.or15.cargoverse.trade.TradePointStructureGenerationBridge;
import cn.or15.cargoverse.trade.structure.FoundationStructureGenerationBridge;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureStart.class)
public abstract class StructureStartMixin {
    @Inject(method = "placeInChunk", at = @At("HEAD"))
    private void cargoverse$prepareFoundationPlan(
        WorldGenLevel level,
        StructureManager structureManager,
        ChunkGenerator generator,
        RandomSource random,
        BoundingBox box,
        ChunkPos chunkPos,
        CallbackInfo callback
    ) {
        FoundationStructureGenerationBridge.beforeChunkPlaced(
            (StructureStart) (Object) this,
            level,
            box
        );
    }

    @Inject(method = "placeInChunk", at = @At("RETURN"))
    private void cargoverse$bindGeneratedTradePointTerminals(
        WorldGenLevel level,
        StructureManager structureManager,
        ChunkGenerator generator,
        RandomSource random,
        BoundingBox box,
        ChunkPos chunkPos,
        CallbackInfo callback
    ) {
        TradePointStructureGenerationBridge.afterChunkPlaced(
            (StructureStart) (Object) this,
            level,
            box
        );
        FoundationStructureGenerationBridge.afterChunkPlaced(
            (StructureStart) (Object) this, level, box);
    }
}
