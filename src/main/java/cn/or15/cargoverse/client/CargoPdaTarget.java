package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInfoAccess;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.network.CargoInspectionPacket;
import cn.or15.cargoverse.network.RequestCargoInfoPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client-side PDA target and its cached summary, shared with the first-person display. */
@EventBusSubscriber(modid=CargoVerseMod.MOD_ID,value=Dist.CLIENT)
public final class CargoPdaTarget {
    private static CargoInspectionView view;
    private static BlockPos requested;
    private static net.minecraft.resources.ResourceLocation dimension;
    private static int remaining,queryTicks,refreshTicks;
    private CargoPdaTarget(){}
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
    public static CargoInspectionView currentView() {
        var mc=Minecraft.getInstance();
        if(view==null||remaining<=0||mc.level==null||mc.screen!=null||!CargoInfoAccess.isHoldingPda(mc.player))return null;
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK
            ||!hit.getBlockPos().equals(requested)||!mc.level.dimension().location().equals(dimension))return null;
        return view;
    }
}

