package cn.or15.cargoverse.client.gui.cargo;

import cn.or15.cargoverse.cargo.CargoInspectionGauge;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.cargo.transport.model.TransportLabels;
import cn.or15.cargoverse.cargo.transport.model.TransportTypes;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Locale;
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
    public static void gauge(GuiGraphics g,CargoInspectionGauge gauge,int x,int y) {
        var background=switch(gauge.kind()) {
            case LIGHT->LIGHT;case PRESSURE->PRESSURE;case HUMIDITY->HUMIDITY;
            case SEALING->SEALING;case CONTAINMENT->CONTAINMENT;
            case TEMPERATURE,THERMAL_REFERENCE->TEMPERATURE;case IMPACT,TILT->SPEED;
        };
        int axisX=x+2,axisWidth=background.width()-5;
        background.draw(g,x,y);
        if(gauge.lower()!=null||gauge.upper()!=null) {
            RANGE_LOWER.draw(g,axisX+(int)Math.round(axisWidth*gauge.lowerFraction())-1,y+1);
            RANGE_UPPER.draw(g,axisX+(int)Math.round(axisWidth*gauge.upperFraction()),y+1);
        }
        if(gauge.current()!=null)
            POINTER.draw(g,axisX+(int)Math.round(axisWidth*gauge.fraction(gauge.current()))-2,y+5);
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
    public static int readingColor(CargoInspectionView.Entry row) {
        var gauge=row.gauge();
        if(gauge.kind()==CargoInspectionGauge.Kind.THERMAL_REFERENCE || gauge.kind()==CargoInspectionGauge.Kind.TEMPERATURE)
            return statusColor(row.state());
        Boolean compliant=gauge.compliant();
        return compliant==null?0xFFAAAAAA:compliant?0xFF88D87A:0xFFE06C75;
    }
    public static int statusColor(String key) {
        return switch(key.substring(key.lastIndexOf('.')+1)) {
            case "protected","safe" -> 0xFF88D87A;
            case "exposed","gap" -> 0xFFE06C75;
            default -> 0xFFAAAAAA;
        };
    }
    public static Component readingTooltip(CargoInspectionView.Entry row) {
        var gauge=row.gauge();
        var text=Component.translatable(row.key());
        if(gauge==null)return text.append("\n").append(Component.translatable(row.state()));
        boolean waterOnly=row.key().equals("transport.cargoverse.property.water_sensitive");
        String description=waterOnly?"water":gauge.kind().name().toLowerCase(Locale.ROOT);
        return text.append("\n").append(readingRange(gauge,waterOnly))
            .append("\n").append(Component.translatable(LANG+"condition_description."+description));
    }
    private static Component readingRange(CargoInspectionGauge gauge,boolean waterOnly) {
        if(gauge.graded())return Component.translatable(LANG+"range_grade",number(gauge.lower()));
        if(gauge.kind()==CargoInspectionGauge.Kind.HUMIDITY)
            return Component.translatable(LANG+(waterOnly?"range_no_immersion":"range_dry"));
        String label=gauge.kind()==CargoInspectionGauge.Kind.THERMAL_REFERENCE?"reference_range":"range";
        String unit=gauge.unit().isEmpty()?"":" "+gauge.unit();
        if(gauge.lower()==null)return Component.translatable(LANG+label+"_max",number(gauge.upper())+unit);
        if(gauge.upper()==null)return Component.translatable(LANG+label+"_min",number(gauge.lower())+unit);
        return Component.translatable(LANG+label,number(gauge.lower()),number(gauge.upper())+unit);
    }
}
