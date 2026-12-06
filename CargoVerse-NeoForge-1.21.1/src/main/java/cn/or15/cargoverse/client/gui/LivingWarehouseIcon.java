package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.client.gui.instrument.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/** One static species preview, independent of individual age, name, colour or health. */
public final class LivingWarehouseIcon {
    public static Component name(String key) { return BuiltInRegistries.ENTITY_TYPE.get(CargoSelectors.entityId(key)).getDescription(); }
    public static IconMonitor.Icon monitorIcon(String key) { return IconMonitor.Icon.content(new MonitorIconSource.Entity(CargoSelectors.entityId(key))); }
    public static void render(GuiGraphics graphics,String key,int x,int y,int size) {
        var icon=MonitorIconTextures.resolve(monitorIcon(key));
        if(icon==null) return;
        graphics.blit(icon.texture(),x,y,size,size,(float)icon.u(),(float)icon.v(),icon.width(),icon.height(),icon.textureWidth(),icon.textureHeight());
    }
    private LivingWarehouseIcon() {}
}
