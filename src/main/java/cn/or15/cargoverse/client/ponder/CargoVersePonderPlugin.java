package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.registry.ModItems;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

public final class CargoVersePonderPlugin implements PonderPlugin {
    static final String AUTOMATIC_CARGO_SCENE = "automatic_loading_and_unloading";
    static final String TUNNEL_ENTRANCE_SCENE = "tunnel_entrance";

    public static void register() {
        PonderIndex.addPlugin(new CargoVersePonderPlugin());
    }

    @Override
    public String getModId() {
        return CargoVerseMod.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ModItems.AUTOMATIC_CARGO_LOADER.getId(), ModItems.AUTOMATIC_CARGO_UNLOADER.getId())
            .addStoryBoard(AUTOMATIC_CARGO_SCENE, AutomaticCargoScenes::loadingAndUnloading);
        helper.forComponents(ModItems.LOGISTICS_TUNNEL_ENTRANCE.getId())
            .addStoryBoard(TUNNEL_ENTRANCE_SCENE, TunnelEntranceScene::build);
    }
}
