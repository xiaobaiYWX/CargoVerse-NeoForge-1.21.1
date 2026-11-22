package cn.or15.cargoverse.client.gui.cargo;

import cn.or15.cargoverse.cargo.CargoInspectionGauge;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.cargo.transport.model.TransportLabels;
import cn.or15.cargoverse.cargo.transport.model.TransportTypes;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;
import static cn.or15.cargoverse.client.gui.cargo.CargoInspectionAtlas.Part.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportPresentation.number;

/** Stateless drawing. Ability metadata is prepared when the view changes, never searched per frame. */
public final class CargoInspectionRenderer {
    private static final String LANG="screen.cargoverse.cargo_pda.";
    private CargoInspectionRenderer() {}
    public record Ability(TransportTypes.Artwork artwork,String item,Component tooltip) {}

    public static List<Ability> abilities(List<CargoInspectionView.Entry> entries) {
        return entries.stream().map(entry->{
            var tooltip=Component.translatable(entry.value(),entry.arguments().toArray());
            var type=TransportTypes.ABILITIES.stream().filter(t->t.id().equals(entry.key())||t.name().equals(entry.key())).findFirst().orElse(null);
            if(type==null)return new Ability(null,null,tooltip);
            var art=TransportLabels.artwork(entry.state());
            return new Ability(art==null?type.artwork():art,type.icon().getPath().startsWith("textures/")?null:type.icon().toString(),tooltip);
        }).toList();
    }
    public static void ability(GuiGraphics g,Ability ability,int x,int y) {
        if(ability.item()!=null){ItemCargoIcon.render(g,ability.item(),x,y,13);return;}
        var art=ability.artwork();if(art==null)return;
        float scale=Math.min(13F/art.width(),13F/art.height());
        int width=Math.max(1,Math.round(art.width()*scale)),height=Math.max(1,Math.round(art.height()*scale));
        g.blit(art.texture(),x+(13-width)/2,y+(13-height)/2,width,height,art.u(),art.v(),
            art.width(),art.height(),art.textureWidth(),art.textureHeight());
    }
    public static void gauge(GuiGraphics g,CargoInspectionGauge gauge,int x,int rowTop) {
        var background=switch(gauge.kind()) {
            case LIGHT->LIGHT;case PRESSURE,LIFETIME->PRESSURE;case HUMIDITY->HUMIDITY;
            case SEALING->SEALING;case CONTAINMENT->CONTAINMENT;case TEMPERATURE->TEMPERATURE;case IMPACT,TILT->SPEED;
        };
        int barX=x+107,barY=rowTop+6,axisX=barX+2;
        background.draw(g,barX,barY);
        RANGE_LOWER.draw(g,axisX+(int)Math.round(51*gauge.lowerFraction())-1,barY+1);
        RANGE_UPPER.draw(g,axisX+(int)Math.round(51*gauge.upperFraction()),barY+1);
        if(gauge.current()!=null)POINTER.draw(g,axisX+(int)Math.round(51*gauge.fraction(gauge.current()))-2,barY+6);
        var icon=switch(gauge.kind()) {
            case LIGHT->ICON_LIGHT;case PRESSURE->ICON_PRESSURE;case HUMIDITY->ICON_HUMIDITY;
            case TEMPERATURE->ICON_TEMPERATURE;case LIFETIME->ICON_LIFETIME;
            case SEALING,CONTAINMENT,IMPACT,TILT->ICON_MECHANICAL;
        };
        icon.draw(g,x+88+(13-icon.width())/2,rowTop+5);
    }
    public static void health(GuiGraphics g,net.minecraft.client.gui.Font font,
                              CargoInspectionView.LivingSummary living,int center,int top) {
        String value=living.hearts()+"x";int width=font.width(value)+11;
        float scale=Math.min(.7F,52F/width);
        g.pose().pushPose();g.pose().translate(center-width*scale/2,top,0);g.pose().scale(scale,scale,1);
        g.drawString(font,value,0,0,0xFFE8D7B2,true);
        g.blitSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("hud/heart/full"),font.width(value)+2,0,9,9);
        g.pose().popPose();
    }
    public static int color(CargoInspectionGauge gauge) {
        Boolean compliant=gauge.compliant();
        return compliant==null?0xFFAAAAAA:compliant?0xFF88D87A:0xFFE06C75;
    }
    public static int statusColor(String key) {
        return switch(key.substring(key.lastIndexOf('.')+1)) {
            case "protected","safe" -> 0xFF88D87A;
            case "exposed","aging","gap","loss" -> 0xFFE06C75;
            default -> 0xFFAAAAAA;
        };
    }
    public static Component readingTooltip(CargoInspectionView.Entry row) {
        var gauge=row.gauge();
        var text=Component.translatable(row.key());
        if(!row.value().isBlank()) text.append(" · ").append(row.value());
        if(gauge==null)return text.append("\n").append(Component.translatable(row.state()));
        String unbounded=Component.translatable(LANG+"unbounded").getString();
        text.append("\n").append(Component.translatable(LANG+"range",
            gauge.lower()==null?unbounded:number(gauge.lower()),gauge.upper()==null?unbounded:number(gauge.upper()),gauge.unit()));
        text.append("\n").append(Component.translatable(LANG+"axis",number(gauge.axisMin()),number(gauge.axisMax()),gauge.unit()));
        if(gauge.kind()==CargoInspectionGauge.Kind.LIFETIME)text.append("\n").append(Component.translatable(LANG+"lifetime_range"));
        if(gauge.kind()==CargoInspectionGauge.Kind.IMPACT)text.append("\n").append(Component.translatable(LANG+"peak_impact_hint"));
        return text.append("\n").append(Component.translatable(row.state()));
    }
}
