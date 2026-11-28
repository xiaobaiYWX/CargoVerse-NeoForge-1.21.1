package cn.or15.cargoverse.client.handbook;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import net.minecraft.resources.ResourceLocation;

public final class HandbookArtwork {
    public static final ResourceLocation ATLAS =
        ResourceLocation.parse("cargoverse:textures/gui/player_shipping_profile/widgets.png");
    public static final GuiAtlasRegion ENTRY_BACKGROUND = new GuiAtlasRegion(126, 87, 114, 12);
    public static final GuiAtlasRegion BACK = new GuiAtlasRegion(126, 103, 10, 10);
    public static final GuiAtlasRegion DELETE = new GuiAtlasRegion(142, 103, 21, 25);
    public static final GuiAtlasRegion SHOW_ON_MAP = new GuiAtlasRegion(169, 103, 14, 12);

    private HandbookArtwork() {}
}
