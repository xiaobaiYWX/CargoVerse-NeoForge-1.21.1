package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class PlayerTradeBeaconWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation.parse("cargoverse:player_trade_beacon");
    public static final String NAME = "broadcast_name";
    public static final String STATUS = "broadcast_status";

    public static void bootstrap() {
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID, List.of(
            WorldUiSurfaceDefinition.overlay(NAME, 352, 32),
            WorldUiSurfaceDefinition.overlay(STATUS, 160, 32))));
    }

    private PlayerTradeBeaconWorldUi() {}
}
