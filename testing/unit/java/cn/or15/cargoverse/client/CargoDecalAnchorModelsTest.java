package cn.or15.cargoverse.client;

import cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CargoDecalAnchorModelsTest {
    private static BakedModel numberedModel() {
        var quads=List.of(new BakedQuad(new int[32],-1,Direction.NORTH,null,true));
        return (BakedModel)Proxy.newProxyInstance(BakedModel.class.getClassLoader(),new Class<?>[]{BakedModel.class},
            (proxy,method,args)->{
                if(method.getName().equals("getQuads")) return quads;
                throw new AssertionError("Unexpected renderer call: "+method.getName());
            });
    }

    @Test void runtimeAnchorWithoutDisplayDataIsTransparentInBothMeshEntryPoints() {
        var model=new CargoDecalAnchorModels.AnchorModel(numberedModel(),Map.of());
        var random=RandomSource.create();
        assertTrue(model.getQuads(null,null,random).isEmpty());
        assertTrue(model.getQuads(null,null,random,ModelData.EMPTY,null).isEmpty());
    }

    @Test void boundBlankDoesNotLeakTheOriginalModel() {
        var model=new CargoDecalAnchorModels.AnchorModel(numberedModel(),Map.of());
        var blank=ModelData.builder().with(CargoDecalAnchorBlockEntity.DISPLAY,null).build();
        assertTrue(model.getQuads(null,null,RandomSource.create(),blank,null).isEmpty());
    }

}
