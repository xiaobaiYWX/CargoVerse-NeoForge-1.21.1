package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

final class PlayerCargoAreaAlignmentButtons {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/natural_cargo_sales.png");
    static Button create(int x,int y,int menuId,int choice,BooleanSupplier manager,IntSupplier selected) {
        return new Button(x,y,18,18,Component.translatable("screen.cargoverse.player_cargo_sales.align."+choice),
            button -> PacketDistributor.sendToServer(new PlayerCargoAreaAlignmentPacket(menuId,choice)),narration -> narration.get()) {
            private boolean pressed;
            @Override public void onClick(double x,double y) { pressed=true;super.onClick(x,y); }
            @Override public void onRelease(double x,double y) { pressed=false; }
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                active=manager.getAsBoolean();
                g.blit(ATLAS,getX(),getY(),84+18*choice,238,18,18,227,256);
                if (!active) g.fill(getX(),getY(),getX()+width,getY()+height,0x88000000);
                else if (pressed) g.fill(getX(),getY(),getX()+width,getY()+height,0x55000000);
                else if (isHoveredOrFocused()) g.fill(getX(),getY(),getX()+width,getY()+height,0x33ffffff);
                if (selected.getAsInt()==choice) g.renderOutline(getX(),getY(),width,height,0xffe4cd74);
            }
        };
    }
    private PlayerCargoAreaAlignmentButtons() {}
}
