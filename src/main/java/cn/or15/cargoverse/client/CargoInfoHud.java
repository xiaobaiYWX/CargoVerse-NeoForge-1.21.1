package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInfoAccess;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.network.CargoInspectionPacket;
import cn.or15.cargoverse.network.RequestCargoInfoPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;

/** PDA summary only. Detailed rules are requested only when the player opens the PDA. */
@EventBusSubscriber(modid=CargoVerseMod.MOD_ID,value=Dist.CLIENT)
public final class CargoInfoHud {
    private static CargoInspectionView view;
    private static BlockPos requested;
    private static net.minecraft.resources.ResourceLocation dimension;
    private static int remaining,queryTicks,refreshTicks;
    private CargoInfoHud(){}
    /** Legacy diagnostic replies no longer populate the runtime HUD. */
    public static void update(boolean found,List<String> ignored){}
    public static void receive(CargoInspectionPacket packet) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||!CargoInfoAccess.isHoldingPda(mc.player)
            ||!packet.dimension().equals(mc.level.dimension().location())||!packet.pos().equals(requested))return;
        view=packet.view();remaining=view==null?0:80;
    }
    private static void clear(){view=null;requested=null;dimension=null;remaining=0;queryTicks=0;refreshTicks=0;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.screen!=null||!CargoInfoAccess.isHoldingPda(mc.player)
            ||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK){clear();return;}
        if(!hit.getBlockPos().equals(requested)||!mc.level.dimension().location().equals(dimension)) {
            view=null;remaining=0;refreshTicks=0;
            requested=hit.getBlockPos().immutable();dimension=mc.level.dimension().location();
        }
        if(remaining>0)remaining--;
        if(queryTicks>0)queryTicks--;
        if(refreshTicks>0)refreshTicks--;
        if(queryTicks>0||refreshTicks>0)return;
        queryTicks=2;refreshTicks=view==null?4:10;
        PacketDistributor.sendToServer(new RequestCargoInfoPacket(requested));
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(view==null||remaining<=0||mc.player==null||mc.screen!=null||!CargoInfoAccess.isHoldingPda(mc.player))return;
        if(!(mc.hitResult instanceof BlockHitResult hit)||!hit.getBlockPos().equals(requested))return;
        var g=e.getGuiGraphics();int x=Math.max(5,Math.min(g.guiWidth()-170,g.guiWidth()/2+12));
        int y=Math.max(8,g.guiHeight()/2-30);
        g.fill(x-4,y-4,x+164,y+43,0xBB101014);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(view.name(),160),x,y,0xFFDFAF5A,false);
        ItemCargoIcon.render(g,view.good(),x,y+12,16);
        g.drawString(mc.font,view.quantity(),x+21,y+16,0xFFE7E7E7,false);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(Component.translatable("screen.cargoverse.cargo_pda.owner",view.owner()).getString(),160),
            x,y+33,0xFF75C9FF,false);
    }
}

