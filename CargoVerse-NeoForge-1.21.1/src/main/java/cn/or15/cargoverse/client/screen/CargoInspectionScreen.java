package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.cargo.CargoInfoAccess;
import cn.or15.cargoverse.cargo.CargoInspectionHold;
import cn.or15.cargoverse.cargo.CargoInspectionService;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.client.CargoPdaTarget;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.cargo.CargoInspectionLayout;
import cn.or15.cargoverse.client.gui.cargo.CargoInspectionRenderer;
import cn.or15.cargoverse.network.CargoInspectionActionPacket;
import cn.or15.cargoverse.network.CargoInspectionPacket;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.UUID;
import static cn.or15.cargoverse.client.gui.cargo.CargoInspectionAtlas.Part.*;
import static cn.or15.cargoverse.client.gui.cargo.CargoInspectionLayout.*;

/** Session and input lifecycle only. Geometry and atlas presentation live in client.gui.cargo. */
public final class CargoInspectionScreen extends CargoScreen {
    private static final String LANG="screen.cargoverse.cargo_pda.";
    private static final int INK=0xFFE8D7B2;
    private CargoInspectionPacket packet;
    private CargoInspectionLayout layout;
    private List<CargoInspectionRenderer.Ability> abilities;
    private Component pendingTooltip;
    private int scroll;
    private boolean pressed,submitted,closed;
    private long holdStarted=-1;
    private UUID hold=CargoInspectionPacket.NONE;

    private CargoInspectionScreen(CargoInspectionPacket packet) {
        super(Component.translatable(LANG+"title"));
        this.packet=packet;
        abilities=CargoInspectionRenderer.abilities(packet.view().abilities());
    }
    public static void receive(CargoInspectionPacket p) {
        var mc=Minecraft.getInstance();
        if(mc.level==null||!mc.level.dimension().location().equals(p.dimension()))return;
        if(p.session().equals(CargoInspectionPacket.NONE)){CargoPdaTarget.receive(p);return;}
        if(mc.screen instanceof CargoInspectionScreen s&&s.packet.session().equals(p.session())){s.update(p);return;}
        if(p.open()&&p.view()!=null&&mc.screen==null&&CargoInfoAccess.isHoldingPda(mc.player))mc.setScreen(new CargoInspectionScreen(p));
    }
    private void update(CargoInspectionPacket p) {
        if(closed)return;
        if(p.view()==null){onClose();return;}
        if(!packet.view().abilities().equals(p.view().abilities()))abilities=CargoInspectionRenderer.abilities(p.view().abilities());
        packet=p;
        submitted=false;
        updateLayout();
        if(!p.hold().equals(hold)) {
            hold=p.hold();
            holdStarted=hold.equals(CargoInspectionPacket.NONE)?-1:Util.getMillis();
            if(!pressed&&!hold.equals(CargoInspectionPacket.NONE)){send(CargoInspectionActionPacket.Action.CANCEL_CLEAR);holdStarted=-1;}
        }
    }
    @Override protected void init(){cancelHold();updateLayout();}
    private void updateLayout() {
        layout=CargoInspectionLayout.fit(width,height,packet.view().readings().size());
        scroll=Math.clamp(scroll,0,layout.maxScroll());
    }
    private void send(CargoInspectionActionPacket.Action action) {
        PacketDistributor.sendToServer(new CargoInspectionActionPacket(packet.session(),hold,action));
    }
    @Override public void tick() {
        if(minecraft.player==null||minecraft.level==null||!CargoInfoAccess.isHoldingPda(minecraft.player)
            ||!minecraft.level.dimension().location().equals(packet.dimension())
            ||minecraft.player.position().distanceToSqr(TradeMapWorldPosition.project(minecraft.level,Vec3.atCenterOf(packet.pos())))
                >CargoInspectionService.REACH*CargoInspectionService.REACH){onClose();return;}
        if(pressed&&!GuiButtonFeedback.leftDown())cancelHold();
        if(pressed&&!submitted&&holdStarted>=0&&Util.getMillis()-holdStarted>=CargoInspectionHold.REQUIRED_MILLIS) {
            submitted=true;pressed=false;
            send(CargoInspectionActionPacket.Action.CONFIRM_CLEAR);
            holdStarted=-1;
        }
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button==0&&layout.clearContains(mx,my)&&packet.view().canClear()&&!submitted) {
            pressed=true;holdStarted=-1;hold=CargoInspectionPacket.NONE;
            send(CargoInspectionActionPacket.Action.BEGIN_CLEAR);
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    private void cancelHold() {
        if(!pressed&&holdStarted<0)return;
        pressed=false;holdStarted=-1;
        send(CargoInspectionActionPacket.Action.CANCEL_CLEAR);
    }
    @Override public void mouseMoved(double mx,double my) {
        if(pressed&&!layout.clearContains(mx,my))cancelHold();
        super.mouseMoved(mx,my);
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {
        if(button==0)cancelHold();
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy) {
        if(sy!=0&&layout.maxScroll()>0&&layout.readingsContain(mx,my)) {
            scroll=Math.clamp(scroll+(sy>0?-1:1),0,layout.maxScroll());
            return true;
        }
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        // Screen's background pass must precede all custom drawing, including text.
        super.render(g,mx,my,partial);
        pendingTooltip=null;
        int x=layout.x(),y=layout.y();
        g.fill(0,0,width,height,0x66000000);
        MAIN.draw(g,x,y);
        var view=packet.view();
        text(g,Component.translatable(LANG+"title"),100,2,180,0.65F,INK,true);
        text(g,Component.literal(view.name()),131,21,116,0.8F,0xFFFFFFFF,true);
        if(view.living()!=null)CargoInspectionRenderer.health(g,font,view.living(),x+35,y+19);
        ItemCargoIcon.render(g,view.good(),20+x,28+y,32);
        Component cargoLabel = !view.good().equals("none") || !view.cargoName().equals(Component.empty())
            ? ItemCargoNames.name(view.good(), view.cargoLabel())
            : Component.translatable(LANG + "empty");
        text(g,cargoLabel,36,63,53,0.6F,INK,true);
        text(g,Component.literal(view.living()==null?view.quantity():view.living().slots()),35,83,53,0.8F,INK,true);
        if(view.living()!=null) {
            tooltip(Component.translatable(LANG+"minimum_health").append(": ")
                .append(cn.or15.cargoverse.cargo.transport.model.TransportPresentation.number(view.living().minimumHealth())+" HP"),4,18,60,9,mx,my);
            tooltip(Component.translatable(LANG+"living_space").append(": ").append(view.living().slots()),4,80,60,20,mx,my);
        }
        tooltip(cargoLabel.copy().append(" · ").append(view.living()==null?view.quantity():view.living().slots()),4,18,60,82,mx,my);
        tooltip(Component.literal(view.name()),70,18,121,15,mx,my);
        field(g,"remaining_space",remainingSpace(view.remainingSpace()),42,mx,my);
        field(g,"mass",Component.literal(view.mass()),64,mx,my);
        field(g,"owner_label",Component.literal(view.owner()),86,mx,my);
        text(g,Component.translatable(LANG+"loss",view.loss()),33,153,59,0.65F,INK,true);
        tooltip(Component.translatable(LANG+"loss_hint"),0,108,66,54,mx,my);
        for(int i=0;i<layout.visibleRows();i++) {
            var row=view.readings().get(i+scroll);
            int rowTop=layout.readingTop(i);
            if(row.gauge()!=null)CargoInspectionRenderer.gauge(g,row.gauge(),x+GAUGE_X,y+rowTop+GAUGE_Y_OFFSET);
            boolean showStatus=row.value().isBlank()||row.gauge()==null;
            var value=showStatus?Component.translatable(row.state()+".short"):Component.literal(row.value());
            int color=showStatus?CargoInspectionRenderer.statusColor(row.state()):CargoInspectionRenderer.readingColor(row);
            text(g,value,STATUS_CENTER_X,rowTop+5,21,0.65F,color,false);
            if(pendingTooltip==null&&layout.contains(mx,my,READINGS_X,rowTop,SCROLL_X-READINGS_X,ROW_HEIGHT))
                pendingTooltip=CargoInspectionRenderer.readingTooltip(row);
        }
        if(layout.maxScroll()>0) {
            int trackTop=y+READINGS_Y+1,trackHeight=READINGS_HEIGHT-2;
            int thumbHeight=Math.max(5,trackHeight*layout.visibleRows()/layout.totalRows());
            int thumbTop=trackTop+(trackHeight-thumbHeight)*scroll/layout.maxScroll();
            g.fill(x+SCROLL_X,trackTop,x+SCROLL_X+2,trackTop+trackHeight,0xFF34200F);
            g.fill(x+SCROLL_X,thumbTop,x+SCROLL_X+2,thumbTop+thumbHeight,0xFFB58C56);
            tooltip(Component.translatable(LANG+"scroll"),SCROLL_X,READINGS_Y,6,READINGS_HEIGHT,mx,my);
        }
        int count=abilities.size(),step=count<=1?0:Math.min(20,78/(count-1)),hovered=-1;
        for(int i=0;i<count;i++) {
            int tabY=12+i*step;
            ABILITY.draw(g,x+200,y+tabY);
            CargoInspectionRenderer.ability(g,abilities.get(i),x+204,y+tabY+3);
            if(layout.contains(mx,my,200,tabY,22,18))hovered=i;
        }
        if(hovered>=0)tooltip(abilities.get(hovered).tooltip(),200,0,22,118,mx,my);
        if(!view.canClear()||submitted)g.fill(x+CLEAR_X,y+CLEAR_Y,x+CLEAR_X+CLEAR_WIDTH,y+CLEAR_Y+CLEAR_HEIGHT,0x99000000);
        boolean hoveringClear=layout.clearContains(mx,my);
        if(hoveringClear) {
            tooltip(Component.translatable(LANG+(view.canClear()?"clear_hint":"owner_only")),CLEAR_X,CLEAR_Y,CLEAR_WIDTH,CLEAR_HEIGHT,mx,my);
        }
        GuiButtonFeedback.draw(g,x+CLEAR_X,y+CLEAR_Y,CLEAR_WIDTH,CLEAR_HEIGHT,hoveringClear&&view.canClear()&&!submitted,pressed);
        if(pressed) {
            int fill=holdStarted<0?0:(int)Math.clamp((Util.getMillis()-holdStarted)*CLEAR_WIDTH/CargoInspectionHold.REQUIRED_MILLIS,0,CLEAR_WIDTH);
            g.fill(x+CLEAR_X,y+CLEAR_Y+CLEAR_HEIGHT-3,x+CLEAR_X+fill,y+CLEAR_Y+CLEAR_HEIGHT,0xFFFFD166);
        }
        if(pendingTooltip!=null)g.renderTooltip(font,font.split(pendingTooltip,240),mx,my);
    }
    private static Component remainingSpace(CargoInspectionView.RemainingSpace space) {
        if (space == null) return Component.literal("---");
        return switch (space.kind()) {
            case SOLID, LIQUID -> Component.literal(space.amount() + " " + space.kind().unit());
            case LIVING -> Component.translatable(LANG + (space.amount() == 1 ? "one_slot" : "slot_count"), space.amount());
        };
    }
    private void field(GuiGraphics g,String label,Component value,int rowY,int mx,int my) {
        boolean remainingSpace=label.equals("remaining_space");
        text(g,Component.translatable(LANG+label),remainingSpace?84:88,rowY+(remainingSpace?6:2),
            remainingSpace?34:29,0.55F,INK,false);
        int valueOffset=switch(label){case "remaining_space"->2;case "owner_label"->-1;default->0;};
        text(g,value,147,rowY+3+valueOffset,83,0.7F,INK,true);
        tooltip(Component.translatable(LANG+label).append(": ").append(value),70,rowY,125,13,mx,my);
    }
    private void text(GuiGraphics g,Component text,int cx,int py,int max,float scale,int color,boolean shadow) {
        float s=Math.min(scale,max/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(layout.x()+cx-font.width(text)*s/2,layout.y()+py,0);
        g.pose().scale(s,s,1);
        g.drawString(font,text,0,0,color,shadow);
        g.pose().popPose();
    }
    private void tooltip(Component value,int px,int py,int width,int height,int mx,int my) {
        if(pendingTooltip==null&&layout.contains(mx,my,px,py,width,height))pendingTooltip=value;
    }
    @Override public void onClose(){closeSession();super.onClose();}
    @Override public void removed(){closeSession();super.removed();}
    private void closeSession() {
        if(closed)return;
        closed=true;
        if(minecraft!=null&&minecraft.getConnection()!=null)send(CargoInspectionActionPacket.Action.CLOSE);
    }
    @Override public boolean isPauseScreen(){return false;}
}
