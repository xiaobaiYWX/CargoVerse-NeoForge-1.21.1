package cn.or15.cargoverse.client.gui.cargo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Single source of atlas crop rectangles, including the intentionally omitted transparent gutters. */
public final class CargoInspectionAtlas {
    public static final int SIZE=256;
    private static final ResourceLocation TEXTURE=ResourceLocation.parse("cargoverse:textures/gui/cargo_inspection.png");
    private CargoInspectionAtlas() {}

    public enum Part {
        MAIN(0,0,200,108), LOSS(0,108,66,67),
        READING_HEAD(0,194,117,18), READING_MIDDLE(0,213,117,16), READING_FOOT(0,230,117,4),
        ACTION(0,235,117,21), CLEAR_BUTTON(64,237,46,16), ABILITY(160,238,22,18),
        SPEED(200,180,56,10), LIGHT(200,191,56,10), PRESSURE(200,202,56,10),
        HUMIDITY(200,213,56,10), SEALING(200,224,56,10), CONTAINMENT(200,235,56,10), TEMPERATURE(200,246,56,10),
        RANGE_LOWER(183,246,2,5), RANGE_UPPER(186,246,2,5), POINTER(183,252,5,4),
        ICON_LIGHT(119,229,13,13), ICON_PRESSURE(135,244,8,12), ICON_HUMIDITY(119,244,13,12),
        ICON_TEMPERATURE(149,229,9,13), ICON_LIFETIME(147,244,12,12), ICON_MECHANICAL(133,229,13,13);

        private final int u,v,width,height;
        Part(int u,int v,int width,int height){this.u=u;this.v=v;this.width=width;this.height=height;}
        public int u(){return u;}
        public int v(){return v;}
        public int width(){return width;}
        public int height(){return height;}
        public void draw(GuiGraphics graphics,int x,int y) {
            graphics.blit(TEXTURE,x,y,u,v,width,height,SIZE,SIZE);
        }
    }
}
