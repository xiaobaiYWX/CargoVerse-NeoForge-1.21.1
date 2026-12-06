package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.function.IntSupplier;

final class PlayerCargoAreaAlignmentButtons {
    static Button create(int x,int y,int menuId,int choice,IntSupplier selected) {
        return new CargoGuiButton(x,y,18,18,Component.translatable("screen.cargoverse.player_cargo_sales.align."+choice),
            button -> PacketDistributor.sendToServer(new PlayerCargoAreaAlignmentPacket(menuId,choice))) {
            @Override protected void renderFace(GuiGraphics g,int mx,int my,float partial) {
                StationBindingArtwork.ALIGNMENT.get(choice).draw(g, StationBindingArtwork.ATLAS, getX(), getY());
                if (!active) g.fill(getX(),getY(),getX()+width,getY()+height,0x88000000);
                if (selected.getAsInt()==choice) g.renderOutline(getX(),getY(),width,height,0xffe4cd74);
            }
        };
    }
    private PlayerCargoAreaAlignmentButtons() {}
}
