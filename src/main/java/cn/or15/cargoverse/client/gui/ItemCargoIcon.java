package cn.or15.cargoverse.client.gui;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
/** Real-item models for cargo UI, not a parallel abstract-good texture atlas. */
public final class ItemCargoIcon {
    public static final ResourceManagerReloadListener RELOAD_LISTENER=resources -> {};
    private ItemCargoIcon() {}
    public static void clearCache() {}
    public static ResourceLocation itemId(String key) {
        String value=key == null ? "" : key;
        int separator=value.indexOf("/variant/");
        if(separator>=0) value=value.substring(0,separator);
        var id=ResourceLocation.tryParse(value);
        return id==null || !BuiltInRegistries.ITEM.containsKey(id) ? ResourceLocation.withDefaultNamespace("air") : id;
    }
    public static IconMonitor.Icon monitorIcon(String key) { if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key)==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) return LivingWarehouseIcon.monitorIcon(key); if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key).isFluid()) return FluidWarehouseIcon.monitorIcon(key); return new IconMonitor.Icon(null,16,16,itemId(key)); }
    public static void render(GuiGraphics graphics,String key,int x,int y,int size) {
        if(size<=0) return;
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key)==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) { LivingWarehouseIcon.render(graphics,key,x,y,size); return; }
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key).isFluid()) {FluidWarehouseIcon.render(graphics,key,x,y,size);return;}
        graphics.pose().pushPose(); graphics.pose().translate(x,y,0);
        graphics.pose().scale(size/16f,size/16f,1);
        graphics.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(itemId(key))),0,0);
        graphics.pose().popPose();
    }
    public static void renderGrid(GuiGraphics graphics,List<String> keys,int x,int y,int width,int size,int gapX,int gapY) {
        if(keys==null || size<=0 || width<=0) return;
        int step=size+Math.max(0,gapX), columns=Math.max(1,(width+Math.max(0,gapX))/step);
        for(int i=0;i<keys.size();i++) render(graphics,keys.get(i),x+i%columns*step,y+i/columns*(size+Math.max(0,gapY)),size);
    }
    public static void render(WorldUiRenderContext context,String key,SurfaceRect bounds,double outward) {
        context.drawItem(new ItemStack(BuiltInRegistries.ITEM.get(itemId(key))),bounds,outward,15728880);
    }
    static boolean isHovered(Matrix4fc pose,int x,int y,int size,double mouseX,double mouseY) {
        if(size<=0 || !Double.isFinite(mouseX) || !Double.isFinite(mouseY) || !Float.isFinite(pose.determinant()) || pose.determinant()==0) return false;
        var local=new Matrix4f(pose).invert().transformPosition(new Vector3f((float)mouseX,(float)mouseY,0));
        return local.x>=x && local.x<x+size && local.y>=y && local.y<y+size;
    }
}
