package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.cargo.transport.model.TransportLabels;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.MonitorIconTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Optional;

/** Display-only pictures with numerical names; no old protection/defect interpretation. */
public final class TransportLabelIcon {
    private TransportLabelIcon() {}
    private static final java.util.Map<String,IconMonitor> MONITORS=boundedCache();
    private static final java.util.Map<String,Optional<IconMonitor.Icon>> ICONS=boundedCache();
    /** Direct per-container numeric values must not create an unbounded lifetime cache. */
    private static <V> java.util.Map<String,V> boundedCache() {
        return new java.util.LinkedHashMap<>(256,0.75f,true) {
            @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,V> eldest) { return size()>256; }
        };
    }
    public static IconMonitor monitor(String code) {
        if(TransportLabels.description(code)==null) throw new IllegalArgumentException("Unknown transport label");
        return MONITORS.computeIfAbsent(code,key->new IconMonitor(new cn.or15.cargoverse.client.gui.instrument.InstrumentInfo(name(key))));
    }
    public static Component name(String code) {
        var line=TransportLabels.description(code);
        return line==null?Component.empty():Component.translatable(line.key(),line.arguments().toArray());
    }
    public static Optional<IconMonitor.Icon> monitorIcon(String code) {
        if(TransportLabels.description(code)==null) return Optional.empty();
        return ICONS.computeIfAbsent(code,TransportLabelIcon::createIcon);
    }
    private static Optional<IconMonitor.Icon> createIcon(String code) {
        var registered=TransportLabels.artwork(code);
        // Resource-pack replacement changes the picture without changing or dropping a condition.
        if(registered!=null) return Optional.of(IconMonitor.Icon.region(registered.texture(),registered.u(),registered.v(),
            registered.width(),registered.height(),registered.textureWidth(),registered.textureHeight()));
        if(code.startsWith("cargoverse:transport/type/") || code.startsWith("cargoverse:transport/capability/")) return Optional.empty();
        String dimension=code.substring("cargoverse:transport/".length());
        String item=switch(dimension.split("/")[1]) {
            case "temperature_sensitive"->"furnace";
            case "refrigerate"->"ice";
            default->"paper";
        };
        return Optional.of(ItemCargoIcon.monitorIcon("minecraft:"+item));
    }
    public static void renderGrid(GuiGraphics graphics,List<String> labels,int x,int y,int width,int size,int gap) {
        int step=size+gap,columns=Math.max(1,(width+gap)/step);
        var client=Minecraft.getInstance(); var window=client.getWindow();
        double mouseX=client.mouseHandler.xpos()*window.getGuiScaledWidth()/window.getScreenWidth();
        double mouseY=client.mouseHandler.ypos()*window.getGuiScaledHeight()/window.getScreenHeight();
        for(int i=0;i<labels.size();i++) {
            var source=monitorIcon(labels.get(i)); if(source.isEmpty()) continue;
            var icon=MonitorIconTextures.resolve(source.get());
            int cx=x+i%columns*step,cy=y+i/columns*step;
            if(icon!=null) {
                float scale=size/(float)Math.max(icon.width(),icon.height());
                int drawnWidth=Math.max(1,Math.round(icon.width()*scale)),drawnHeight=Math.max(1,Math.round(icon.height()*scale));
                graphics.blit(icon.texture(),cx+(size-drawnWidth)/2,cy+(size-drawnHeight)/2,drawnWidth,drawnHeight,
                    icon.u(),icon.v(),icon.width(),icon.height(),icon.textureWidth(),icon.textureHeight());
            }
            if(client.screen!=null && graphics.containsPointInScissor((int)mouseX,(int)mouseY)
                && ItemCargoIcon.isHovered(graphics.pose().last().pose(),cx,cy,size,mouseX,mouseY))
                client.screen.setTooltipForNextRenderPass(name(labels.get(i)));
        }
    }
}
