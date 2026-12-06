package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

final class StationBindingArtwork {
    static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/shared/station_binding.png");
    static final GuiAtlasRegion TRADE_LABEL_BODY = new GuiAtlasRegion(2, 2, 73, 18);
    static final GuiAtlasRegion TRADE_LABEL_CAP = new GuiAtlasRegion(75, 2, 16, 18);
    static final GuiAtlasRegion BEACON_LABEL = new GuiAtlasRegion(96, 2, 93, 18);
    static final GuiAtlasRegion NATURAL_CHECK = new GuiAtlasRegion(2, 25, 12, 10);
    static final GuiAtlasRegion PLAYER_CHECK = new GuiAtlasRegion(18, 25, 11, 10);
    static final GuiAtlasRegion BEACON_CHECK = new GuiAtlasRegion(33, 25, 12, 10);
    static final List<GuiAtlasRegion> ALIGNMENT = List.of(
        new GuiAtlasRegion(2, 40, 18, 18),
        new GuiAtlasRegion(24, 40, 18, 18),
        new GuiAtlasRegion(46, 40, 18, 18)
    );

    private StationBindingArtwork() {}
}
