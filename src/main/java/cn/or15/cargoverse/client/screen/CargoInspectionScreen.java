package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.transport.model.TransportTypes;
import cn.or15.cargoverse.client.CargoInfoHud;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Atlas-assembled, server-refreshed PDA. No transport simulation on the client. */
public final class CargoInspectionScreen extends Screen {
    private static final ResourceLocation ATLAS=ResourceLocation.parse("cargoverse:textures/gui/cargo_inspection.png");
    private static final String LANG="screen.cargoverse.cargo_pda.";
    private static final int INK=0xFFE8D7B2;
    private static final int READINGS_Y=108,READINGS_HEIGHT=43;
    private static final int CLEAR_X=147,CLEAR_WIDTH=46,CLEAR_HEIGHT=16;
    private CargoInspectionPacket packet;
    private int x,y,scroll,ticks;
    private boolean pressed,submitted,closed;
    private long holdStarted=-1;
    private UUID hold=CargoInspectionPacket.NONE;
    private final List<Runnable> tooltips=new ArrayList<>();
    private CargoInspectionScreen(CargoInspectionPacket packet){super(Component.translatable(LANG+"title"));this.packet=packet;}
    public static void receive(CargoInspectionPacket p) {
        var mc=Minecraft.getInstance();
        if(mc.level==null||!mc.level.dimension().location().equals(p.dimension()))return;
        if(p.session().equals(CargoInspectionPacket.NONE)){CargoInfoHud.receive(p);return;}
        if(mc.screen instanceof CargoInspectionScreen s&&s.packet.session().equals(p.session())){s.update(p);return;}
        if(p.open()&&p.view()!=null&&mc.screen==null&&CargoInfoAccess.isHoldingPda(mc.player))mc.setScreen(new CargoInspectionScreen(p));
    }
    private void update(CargoInspectionPacket p) {
        if(closed)return;
        if(p.view()==null){onClose();return;}
        if(packet.view().readings().isEmpty()!=p.view().readings().isEmpty())cancelHold();
        packet=p;submitted=false;
        scroll=Math.clamp(scroll,0,Math.max(0,p.view().readings().size()-2));
        if(!p.hold().equals(hold)) {
            hold=p.hold();holdStarted=hold.equals(CargoInspectionPacket.NONE)?-1:Util.getMillis();
            if(!pressed&&!hold.equals(CargoInspectionPacket.NONE)){send(CargoInspectionActionPacket.Action.CANCEL_CLEAR);holdStarted=-1;}
        }
    }
    @Override protected void init(){x=(width-222)/2;y=(height-182)/2;}
    private boolean hasReadings(){return !packet.view().readings().isEmpty();}
    private int actionY(){return READINGS_Y+(hasReadings()?READINGS_HEIGHT:0);}
    private int clearButtonY(){return actionY()+2;}
    private void send(CargoInspectionActionPacket.Action action) {
        PacketDistributor.sendToServer(new CargoInspectionActionPacket(packet.session(),hold,action));
    }
    @Override public void tick() {
        if(minecraft.player==null||minecraft.level==null||!CargoInfoAccess.isHoldingPda(minecraft.player)
            ||!minecraft.level.dimension().location().equals(packet.dimension())){onClose();return;}
        if(++ticks%20==0)send(CargoInspectionActionPacket.Action.REFRESH);
        if(pressed&&(!minecraft.isWindowActive()||GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),GLFW.GLFW_MOUSE_BUTTON_LEFT)!=GLFW.GLFW_PRESS))cancelHold();
        if(pressed&&!submitted&&holdStarted>=0&&Util.getMillis()-holdStarted>=3000) {
            submitted=true;pressed=false;send(CargoInspectionActionPacket.Action.CONFIRM_CLEAR);holdStarted=-1;
        }
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button==0&&inside(mx,my,CLEAR_X,clearButtonY(),CLEAR_WIDTH,CLEAR_HEIGHT)&&packet.view().canClear()&&!submitted) {
            pressed=true;holdStarted=-1;hold=CargoInspectionPacket.NONE;send(CargoInspectionActionPacket.Action.BEGIN_CLEAR);return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    private void cancelHold(){if(!pressed&&holdStarted<0)return;pressed=false;holdStarted=-1;send(CargoInspectionActionPacket.Action.CANCEL_CLEAR);}
    @Override public void mouseMoved(double mx,double my){if(pressed&&!inside(mx,my,CLEAR_X,clearButtonY(),CLEAR_WIDTH,CLEAR_HEIGHT))cancelHold();super.mouseMoved(mx,my);}
    @Override public boolean mouseReleased(double mx,double my,int button){if(button==0)cancelHold();return super.mouseReleased(mx,my,button);}
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy) {
        if(hasReadings()&&inside(mx,my,83,READINGS_Y,117,READINGS_HEIGHT)) {scroll=Math.clamp(scroll+(sy>0?-1:1),0,Math.max(0,packet.view().readings().size()-2));return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        tooltips.clear();
        g.fill(0,0,width,height,0x66000000);
        piece(g,0,0,0,0,200,108);
        piece(g,0,108,0,108,66,67);
        if(hasReadings()) {
            // Atlas rows 209 and 227 separate authored pieces; they are transparent gutters.
            piece(g,83,READINGS_Y,0,189,117,20);
            piece(g,83,READINGS_Y+20,0,210,117,17);
            piece(g,83,READINGS_Y+37,0,228,117,6);
        }
        piece(g,83,actionY(),0,235,117,21);
        var v=packet.view();
        text(g,Component.translatable(LANG+"title"),100,2,180,0.65F,INK,true);
        text(g,Component.literal(v.name()),131,21,116,0.8F,INK,true);
        ItemCargoIcon.render(g,v.good(),17+x,28+y,32);
        text(g,Component.literal(v.cargoName().isBlank()?Component.translatable(LANG+"empty").getString():v.cargoName()),33,63,53,0.6F,INK,true);
        text(g,Component.literal(v.quantity()),33,87,53,0.8F,INK,true);
        tooltip(g,Component.literal(v.cargoName()).append(" · ").append(v.quantity()),4,18,60,82,mx,my);
        tooltip(g,Component.literal(v.name()),70,18,121,15,mx,my);
        field(g,"price",v.price(),42,mx,my);
        field(g,"mass",v.mass(),64,mx,my);
        field(g,"owner_label",v.owner(),86,mx,my);
        text(g,Component.translatable(LANG+"loss",v.loss()),33,157,59,0.65F,INK,true);
        tooltip(g,Component.translatable(LANG+"loss_hint"),0,108,66,67,mx,my);
        for(int i=0;i<2&&i+scroll<v.readings().size();i++) {
            var row=v.readings().get(i+scroll);int rowY=114+i*18;
            if(row.key().endsWith("temperature"))piece(g,88,rowY-2,119,226,12,17);
            else piece(g,88,rowY-2,133,226,12,17);
            text(g,Component.translatable(row.key()).append(": ").append(row.value()),135,rowY,55,0.57F,INK,false);
            int color=row.state().equals("transport.cargoverse.risk.safe")?0xFF88D87A:
                row.state().endsWith("unknown")?0xFFAAAAAA:0xFFE06C75;
            text(g,Component.translatable(row.state()),185,rowY,21,0.52F,color,false);
            tooltip(g,Component.translatable(row.key()).append(": ").append(row.value()).append(" — ").append(Component.translatable(row.state())),
                83,rowY-3,117,18,mx,my);
        }
        if(v.readings().size()>2)tooltip(g,Component.translatable(LANG+"scroll"),83,READINGS_Y,117,READINGS_HEIGHT,mx,my);
        int count=v.abilities().size(),step=count<=1?0:Math.min(20,78/(count-1));
        int hovered=-1;
        for(int i=0;i<count;i++) {
            int tabY=12+i*step;
            piece(g,200,tabY,160,238,22,18);
            ability(g,v.abilities().get(i),204,tabY+3);
            if(inside(mx,my,200,tabY,22,18))hovered=i;
        }
        if(hovered>=0) {
            var entry=v.abilities().get(hovered);
            tooltip(g,resolve(entry.value()),200,0,22,118,mx,my);
        }
        int buttonY=clearButtonY();
        if(!v.canClear()||submitted)g.fill(x+CLEAR_X,y+buttonY,x+CLEAR_X+CLEAR_WIDTH,y+buttonY+CLEAR_HEIGHT,0x99000000);
        if(inside(mx,my,CLEAR_X,buttonY,CLEAR_WIDTH,CLEAR_HEIGHT)) {
            g.renderOutline(x+CLEAR_X,y+buttonY,CLEAR_WIDTH,CLEAR_HEIGHT,INK);
            tooltip(g,Component.translatable(LANG+(v.canClear()?"clear_hint":"owner_only")),CLEAR_X,buttonY,CLEAR_WIDTH,CLEAR_HEIGHT,mx,my);
        }
        if(pressed) {
            int fill=holdStarted<0?0:(int)Math.clamp((Util.getMillis()-holdStarted)*CLEAR_WIDTH/3000,0,CLEAR_WIDTH);
            g.fill(x+CLEAR_X,y+buttonY+CLEAR_HEIGHT-3,x+CLEAR_X+fill,y+buttonY+CLEAR_HEIGHT,0xFFFFD166);
        }
        if(!tooltips.isEmpty())tooltips.getFirst().run();
    }
    private void field(GuiGraphics g,String label,String value,int rowY,int mx,int my) {
        text(g,Component.translatable(LANG+label),88,rowY+2,29,0.55F,INK,false);
        text(g,Component.literal(value),147,rowY+3,83,0.7F,INK,true);
        tooltip(g,Component.translatable(LANG+label).append(": ").append(value),70,rowY,125,13,mx,my);
    }
    private void ability(GuiGraphics g,CargoInspectionView.Entry entry,int px,int py) {
        var type=TransportTypes.ABILITIES.stream().filter(t->t.id().equals(entry.key())||t.name().equals(entry.key())).findFirst().orElse(null);
        if(type==null)return;
        var art=cn.or15.cargoverse.cargo.transport.model.TransportLabels.artwork(entry.state());
        if(art==null)art=type.artwork();
        if(type.icon().getPath().startsWith("textures/")) {
            float s=Math.min(13F/art.width(),13F/art.height());
            int w=Math.max(1,Math.round(art.width()*s)),h=Math.max(1,Math.round(art.height()*s));
            g.blit(art.texture(),x+px+(13-w)/2,y+py+(13-h)/2,w,h,art.u(),art.v(),
                art.width(),art.height(),art.textureWidth(),art.textureHeight());
        } else ItemCargoIcon.render(g,type.icon().toString(),x+px,y+py,13);
    }
    private void piece(GuiGraphics g,int px,int py,int u,int v,int w,int h){g.blit(ATLAS,x+px,y+py,u,v,w,h,256,256);}
    private void text(GuiGraphics g,Component text,int cx,int py,int max,float scale,int color,boolean shadow) {
        float s=Math.min(scale,max/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();g.pose().translate(x+cx-font.width(text)*s/2,y+py,0);g.pose().scale(s,s,1);
        g.drawString(font,text,0,0,color,shadow);g.pose().popPose();
    }
    private boolean inside(double mx,double my,int px,int py,int w,int h){return mx>=x+px&&mx<x+px+w&&my>=y+py&&my<y+py+h;}
    private void tooltip(GuiGraphics g,Component value,int px,int py,int w,int h,int mx,int my){
        if(inside(mx,my,px,py,w,h))tooltips.add(()->g.renderTooltip(font,font.split(value,240),mx,my));
    }
    private static Component resolve(String line) {
        if(!CargoInfoResponsePacket.isTranslationLine(line))return Component.literal(line);
        var args=CargoInfoResponsePacket.translationArgs(line).stream().map(s->(Object)(CargoInfoResponsePacket.isArgKey(s)
            ?Component.translatable(CargoInfoResponsePacket.argKeyValue(s)):s)).toArray();
        return Component.translatable(CargoInfoResponsePacket.translationKey(line),args);
    }
    @Override public void onClose(){closeSession();super.onClose();}
    @Override public void removed(){closeSession();super.removed();}
    private void closeSession(){if(closed)return;closed=true;if(minecraft!=null&&minecraft.getConnection()!=null)send(CargoInspectionActionPacket.Action.CLOSE);}
    @Override public boolean isPauseScreen(){return false;}
}
