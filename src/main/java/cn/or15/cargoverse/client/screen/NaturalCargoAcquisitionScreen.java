package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.NaturalCargoAcquisitionMenu;
import cn.or15.cargoverse.menu.NaturalCargoAcquisitionRow;
import net.minecraft.ChatFormatting;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Read-only acquisition catalogue. Selection never leaves this screen or changes terminal instruments. */
public final class NaturalCargoAcquisitionScreen extends AbstractContainerScreen<NaturalCargoAcquisitionMenu> {
    private static final ResourceLocation ATLAS=ResourceLocation.parse("cargoverse:textures/gui/natural_cargo_sales.png");
    private int scrollRow;
    private String selected="";
    public NaturalCargoAcquisitionScreen(NaturalCargoAcquisitionMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);imageWidth=227;imageHeight=208;inventoryLabelY=-10000;
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {}
    @Override protected void init() {
        super.init();
        for(int cell=0;cell<15;cell++) {
            final int offset=cell;
            addRenderableWidget(new Button(leftPos+4+(cell%5)*44,topPos+68+(cell/5)*36,40,33,
                Component.empty(),button->{
                    int index=scrollRow*5+offset;
                    if(index<menu.rows().size())selected=menu.rows().get(index).key();
                },narration->narration.get()) {
                    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                        int index=scrollRow*5+offset;
                        active=index<menu.rows().size();
                        if(!active)return;
                        setMessage(ItemCargoNames.name(menu.rows().get(index).key()));
                        if(isHoveredOrFocused())g.renderOutline(getX(),getY(),width,height,0xffe9d7bc);
                    }
                });
        }
        addRenderableWidget(new Button(leftPos+199,topPos+179,27,27,Component.translatable("gui.done"),b->onClose(),narration->narration.get()) {
            private boolean pressed;
            @Override public void onClick(double x,double y) {pressed=true;}
            @Override public void onRelease(double x,double y) {
                if(!pressed)return;pressed=false;if(clicked(x,y))onPress();
            }
            @Override protected void renderWidget(GuiGraphics g,int x,int y,float partial) {
                if(pressed)g.fill(getX(),getY(),getX()+width,getY()+height,0x55000000);
                else if(isHoveredOrFocused())g.fill(getX(),getY(),getX()+width,getY()+height,0x22ffffff);
                if(pressed||isHoveredOrFocused())g.renderOutline(getX(),getY(),width,height,0xffffffff);
            }
        });
    }
    private int maxScroll() {return Math.max(0,(menu.rows().size()+4)/5-3);}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(x>=leftPos&&x<leftPos+imageWidth&&y>=topPos+64&&y<topPos+177) {
            scrollRow=Math.clamp(scrollRow-(int)Math.signum(dy),0,maxScroll());return true;
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        g.blit(ATLAS,leftPos,topPos,0,0,227,208,227,256);
        g.drawString(font,title,leftPos+4,topPos+3,0xff333333,false);
        scrollRow=Math.min(scrollRow,maxScroll());
        if(menu.rows().stream().noneMatch(row->row.key().equals(selected)))
            selected=menu.rows().isEmpty()?"":menu.rows().getFirst().key();
        var selectedRow=menu.rows().stream().filter(row->row.key().equals(selected)).findFirst().orElse(null);
        header(g,8,"market",selectedRow==null?"---":selectedRow.marketPrice()+" VB");
        header(g,82,"current",selectedRow==null?"---":selectedRow.acquisitionPrice()+" VB");
        header(g,156,"change",change(selectedRow));
        if(selectedRow!=null)g.drawString(font,font.plainSubstrByWidth(ItemCargoNames.name(selectedRow.key()).getString(),215),leftPos+5,topPos+53,0xffffffff,false);
        else g.drawString(font,text("empty"),leftPos+5,topPos+53,0xffffffff,false);
        for(int i=0;i<15;i++) {
            int index=scrollRow*5+i;if(index>=menu.rows().size())break;
            var row=menu.rows().get(index);int x=leftPos+4+(i%5)*44,y=topPos+68+(i/5)*36;
            g.blit(ATLAS,x,y,0,223,40,33,227,256);
            ItemCargoIcon.render(g,row.key(),x+10,y+3,20);
            if(row.key().equals(selected)) {
                g.fill(x+1,y+1,x+39,y+32,0x22ffffff);
                g.renderOutline(x,y,40,33,0xffffffff);
                g.blit(ATLAS,x+15,y-2,40,234,10,7,227,256);
            }
            String amount=quantity(row);
            float scale=Math.min(.7f,30f/Math.max(1,font.width(amount)));
            g.pose().pushPose();g.pose().translate(x+20,y+26,0);g.pose().scale(scale,scale,1);
            g.drawString(font,amount,-font.width(amount)/2,0,0xffffffff,false);g.pose().popPose();
            if(row.soldOut()) {
                // Vanilla item rendering uses a raised GUI depth; draw the stamp
                // above both the item model and the card's selection highlight.
                g.pose().pushPose();
                g.pose().translate(0,0,200);
                g.blit(ATLAS,x,y+5,40,14,40,241,44,15,227,256);
                g.pose().popPose();
            }
        }
        if(maxScroll()>0) {
            int h=Math.max(8,108*3/((menu.rows().size()+4)/5));
            int y=topPos+68+(108-h)*scrollRow/maxScroll();
            g.fill(leftPos+223,topPos+68,leftPos+225,topPos+176,0x55000000);
            g.fill(leftPos+223,y,leftPos+225,y+h,0xffd4c0a3);
        }
    }
    private void header(GuiGraphics g,int x,String label,String value) {
        g.pose().pushPose();g.pose().translate(leftPos+x,topPos+23,0);g.pose().scale(.65f,.65f,1);
        g.drawString(font,text(label),0,0,0xffcdbca8,false);g.pose().popPose();
        float scale=Math.min(1f,62f/Math.max(1,font.width(value)));
        g.pose().pushPose();g.pose().translate(leftPos+x,topPos+31,0);g.pose().scale(scale,scale,1);
        g.drawString(font,value,0,0,0xffffffff,false);g.pose().popPose();
    }
    static String change(NaturalCargoAcquisitionRow row) {
        if(row==null)return "---";
        if(row.marketPrice()==0)return row.acquisitionPrice()==0?"0%":"---";
        var value=BigDecimal.valueOf((long)row.acquisitionPrice()-row.marketPrice()).multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(row.marketPrice()),1,RoundingMode.HALF_UP).stripTrailingZeros();
        return (value.signum()>0?"+":"")+value.toPlainString()+"%";
    }
    static String quantity(NaturalCargoAcquisitionRow row) {
        return row.unlimited()?"∞":BigDecimal.valueOf(row.remaining()).divide(BigDecimal.valueOf(row.operationStep()),6,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static Component text(String key) {return Component.translatable("screen.cargoverse.cargo_acquisition."+key);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        for(int cell=0;cell<15;cell++) {
            int index=scrollRow*5+cell;if(index>=menu.rows().size())break;
            if(isHovering(4+(cell%5)*44,68+(cell/5)*36,40,33,mx,my)) {
                var row=menu.rows().get(index);
                String unit=CargoSelectors.kind(row.key()).unit();
                g.renderComponentTooltip(font,List.of(ItemCargoNames.name(row.key()),
                    Component.literal(row.key()).withStyle(ChatFormatting.DARK_GRAY),
                    Component.translatable("screen.cargoverse.cargo_acquisition.unit",row.operationStep()+" "+unit),
                    Component.translatable("screen.cargoverse.cargo_acquisition.available",row.unlimited()?text("unlimited").getString():quantity(row))),mx,my);
                break;
            }
        }
    }
}
