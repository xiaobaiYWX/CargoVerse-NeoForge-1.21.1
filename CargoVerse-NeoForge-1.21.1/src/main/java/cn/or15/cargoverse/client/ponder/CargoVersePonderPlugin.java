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
    static final String PLAYER_TRADING_POST_SCENE = "player_trading_post";
    static final String PADDOCK_SCENE = "paddock_system";
    static final String CONTAINER_CONNECTION_SCENE = "container_connection";
    static final String CONTAINER_BUILDER_SCENE = "container_builder";
    static final String NAVIGATION_TOWER_SCENE = "navigation_tower";
    static final String VEHICLE_INSTRUMENTS_SCENE = "vehicle_instruments";
    static final String BALLAST_BLOCKS_SCENE = "ballast_blocks";
    static final String NAVIGATION_GUIDE_CONTROLS_SCENE = "guiding_desk_0";
    static final String NAVIGATION_GUIDE_AIRSHIP_SCENE = "guiding_desk_1";
    static final String SLIDE_RAIL_SCENE = "slide_rail";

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
        helper.forComponents(ModItems.PLAYER_TRADE_POINT.getId(), ModItems.PLAYER_CONTAINER_LOADER.getId(),
                ModItems.PLAYER_CARGO_UNLOADER.getId())
            .addStoryBoard(PLAYER_TRADING_POST_SCENE, PlayerTradingPostScene::build);
        helper.forComponents(ModItems.ENCLOSURE_CORE.getId(), ModItems.ENCLOSURE_FENCE.getId())
            .addStoryBoard(PADDOCK_SCENE, PaddockScene::build);
        helper.forComponents(ModItems.CARGO_DOCKING_CONNECTOR.getId(), ModItems.CARGO_DOCKING_PORT.getId())
            .addStoryBoard(CONTAINER_CONNECTION_SCENE, ContainerConnectionScene::build);
        helper.forComponents(ModItems.CARGO_BUILDER.getId())
            .addStoryBoard(CONTAINER_BUILDER_SCENE, ContainerBuilderScene::build);
        helper.forComponents(ModItems.PLAYER_TRADE_BEACON.getId())
            .addStoryBoard(NAVIGATION_TOWER_SCENE, NavigationTowerScene::build);
        helper.forComponents(ModItems.VEHICLE_INSTRUMENT_BASE.getId(), ModItems.VEHICLE_COMPASS.getId(),
                ModItems.VEHICLE_ATTITUDE_INDICATOR.getId(), ModItems.VEHICLE_VERTICAL_SPEED_INDICATOR.getId(),
                ModItems.VEHICLE_TRACK_DEVIATION_INDICATOR.getId(), ModItems.VEHICLE_ALTIMETER.getId(),
                ModItems.VEHICLE_SPEEDOMETER_MPS.getId(), ModItems.VEHICLE_SPEEDOMETER_KPH.getId(),
                ModItems.VEHICLE_SPEEDOMETER_KNOTS.getId(), ModItems.VEHICLE_BAROMETER.getId())
            .addStoryBoard(VEHICLE_INSTRUMENTS_SCENE, VehicleInstrumentsScene::build);
        helper.forComponents(ModItems.MASS_TRIM_BLOCK.getId())
            .addStoryBoard(BALLAST_BLOCKS_SCENE, BallastBlocksScene::build);
        helper.addStoryBoard(ModItems.NAVIGATION_GUIDE.getId(), NAVIGATION_GUIDE_CONTROLS_SCENE, NavigationGuideScenes::controls);
        helper.addStoryBoard(ModItems.NAVIGATION_GUIDE.getId(), NAVIGATION_GUIDE_AIRSHIP_SCENE, NavigationGuideScenes::airship)
            .orderAfter(NAVIGATION_GUIDE_CONTROLS_SCENE);
        helper.forComponents(ModItems.CARGO_RAIL.getId(), ModItems.CARGO_RAIL_STOP.getId(), ModItems.CARGO_RAIL_INTERFACE.getId())
            .addStoryBoard(SLIDE_RAIL_SCENE, SlideRailScene::build);
    }
}
