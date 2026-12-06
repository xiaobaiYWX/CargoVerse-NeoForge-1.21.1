package cn.or15.cargoverse.client.gui.cargo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Atlas crops for the fixed background and the overlaid indicators. */
public final class CargoInspectionAtlas {
    public static final int SIZE=256;
    private static final ResourceLocation TEXTURE=ResourceLocation.parse("cargoverse:textures/gui/cargo_inspection.png");
    private CargoInspectionAtlas() {}

    public enum Part {
        MAIN(0,0,200,184), CLEAR_BUTTON(146,165,46,16), ABILITY(114,238,22,18),
        SPEED(57,246,56,10), LIGHT(0,191,56,10), PRESSURE(0,202,56,10),
        HUMIDITY(0,213,56,10), SEALING(0,224,56,10), CONTAINMENT(0,235,56,10), TEMPERATURE(0,246,56,10),
        RANGE_LOWER(114,232,2,5), RANGE_UPPER(117,232,2,5), POINTER(120,232,5,5);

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
