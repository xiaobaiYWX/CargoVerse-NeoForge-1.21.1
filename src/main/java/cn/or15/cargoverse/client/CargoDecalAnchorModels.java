package cn.or15.cargoverse.client;

import cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import java.util.*;

/** Uses already-baked static decals inside chunk/Sable meshes. No BER and no per-frame allocations. */
public final class CargoDecalAnchorModels {
    private CargoDecalAnchorModels() {}
    public static void replaceBakedModels(ModelEvent.ModifyBakingResult event) {
        var pictures=new HashMap<BlockState,BakedModel>();
        for(var block:net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if(!cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.isDisplayDecal(block)) continue;
            for(var state:block.getStateDefinition().getPossibleStates()) {
                var model=event.getModels().get(BlockModelShaper.stateToModelLocation(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block),state));
                if(model!=null) pictures.put(state,model);
            }
        }
        var frozen=Map.copyOf(pictures);
        for(var holder:List.of(ModBlocks.CARGO_ARTWORK_DISPLAY_ANCHOR,ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR))
            for(var state:holder.get().getStateDefinition().getPossibleStates()) {
                var id=BlockModelShaper.stateToModelLocation(holder.getId(),state); var original=event.getModels().get(id);
                if(original!=null) event.getModels().put(id,new AnchorModel(original,frozen));
            }
    }
    static final class AnchorModel extends BakedModelWrapper<BakedModel> {
        private final Map<BlockState,BakedModel> pictures;
        AnchorModel(BakedModel original,Map<BlockState,BakedModel> pictures) {
            super(original); this.pictures=pictures;
        }
        @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState state,ModelData input) {
            return world.getBlockEntity(pos) instanceof CargoDecalAnchorBlockEntity anchor?anchor.getModelData():input;
        }
        @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random) {
            // Both runtime anchor types are blank until their bound artwork is available.
            return List.of();
        }
        @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,ModelData data,RenderType layer) {
            if(!data.has(CargoDecalAnchorBlockEntity.DISPLAY)) return List.of();
            var display=data.get(CargoDecalAnchorBlockEntity.DISPLAY);
            if(display==null || display.isAir()) return List.of();
            var model=pictures.get(display);
            return model==null?List.of():model.getQuads(display,side,random,ModelData.EMPTY,layer);
        }
        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state,RandomSource random,ModelData data) {
            return ChunkRenderTypeSet.of(RenderType.cutout());
        }
    }
}
