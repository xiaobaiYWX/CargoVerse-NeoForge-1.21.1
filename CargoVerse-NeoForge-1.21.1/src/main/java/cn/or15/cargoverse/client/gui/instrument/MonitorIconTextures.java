package cn.or15.cargoverse.client.gui.instrument;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import java.util.*;

/** Bounded 64px GUI snapshots. At most two new icons/frame; no FBO/readback inside a block renderer. */
public final class MonitorIconTextures {
    private static final int SIZE=64, LIMIT=256;
    // Match the container preview's 45-degree view and 28-degree downward pitch.
    private static final float ENTITY_YAW=225f;
    private static final float ENTITY_PITCH=(float)Math.toRadians(28);
    private static final Map<MonitorIconSource,ResourceLocation> CACHE=new LinkedHashMap<>(16,.75f,true);
    private static final Set<MonitorIconSource> PENDING=new LinkedHashSet<>();
    private static final Set<MonitorIconSource> FAILED=new HashSet<>();
    public static IconMonitor.Icon resolve(IconMonitor.Icon icon) {
        if(icon.source()==null) return icon;
        var texture=CACHE.get(icon.source());
        if(texture==null) {
            if(FAILED.size()<LIMIT && !FAILED.contains(icon.source()) && PENDING.size()<LIMIT) PENDING.add(icon.source());
            return null;
        }
        return new IconMonitor.Icon(texture,SIZE,SIZE);
    }
    public static void beginFrame() {
        if(Minecraft.getInstance().level==null) return;
        for(int i=0;i<2 && !PENDING.isEmpty();i++) {
            var source=PENDING.iterator().next(); PENDING.remove(source);
            try {
                var texture=capture(source); CACHE.put(source,texture);
                if(CACHE.size()>LIMIT) {var first=CACHE.keySet().iterator().next(); Minecraft.getInstance().getTextureManager().release(CACHE.remove(first));}
            } catch(RuntimeException error) {
                // One broken addon renderer must not break all terminal rendering or retry every frame.
                FAILED.add(source);
                // A saturated failure cache stops new captures until world/resource cleanup.
                // Evicting failures would repeatedly retry broken addon renderers every frame.
                if(FAILED.size()>=LIMIT) PENDING.clear();
                cn.or15.cargoverse.CargoVerseMod.LOGGER.warn("Could not rasterize monitor icon {}",source.getClass().getSimpleName(),error);
            }
        }
    }
    private static ResourceLocation capture(MonitorIconSource source) {
        var mc=Minecraft.getInstance();
        int framebuffer=GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int[] viewport=new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT,viewport);
        var target=new TextureTarget(SIZE,SIZE,true,Minecraft.ON_OSX);
        var modelView=RenderSystem.getModelViewStack(); modelView.pushMatrix(); modelView.identity(); RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        ResourceLocation snapshot = null;
        try {
            target.setClearColor(0,0,0,0); target.clear(Minecraft.ON_OSX); target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0,16,16,0,-1000,1000),VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.setShaderColor(1,1,1,1); RenderSystem.enableDepthTest();
            var graphics=new GuiGraphics(mc,mc.renderBuffers().bufferSource());
            if(source instanceof MonitorIconSource.Item item) graphics.renderItem(item.sample(),0,0);
            else if(source instanceof MonitorIconSource.Fluid fluid) {
                var sample=fluid.sample(); var extension=IClientFluidTypeExtensions.of(sample.getFluid());
                var still=extension.getStillTexture(sample); if(still==null) throw new IllegalArgumentException("No fluid still texture");
                var sprite=mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still); int tint=extension.getTintColor(sample);
                graphics.setColor((tint>>16&255)/255f,(tint>>8&255)/255f,(tint&255)/255f,(tint>>>24)/255f);
                graphics.blit(0,0,0,16,16,sprite); graphics.setColor(1,1,1,1);
            } else if(source instanceof MonitorIconSource.Entity entity) {
                if(!BuiltInRegistries.ENTITY_TYPE.containsKey(entity.type())) throw new IllegalArgumentException("Unknown entity icon");
                var preview=BuiltInRegistries.ENTITY_TYPE.get(entity.type()).create(mc.level);
                if(!(preview instanceof LivingEntity living)) throw new IllegalArgumentException("Not a living entity icon");
                living.setYRot(ENTITY_YAW);
                living.yRotO=ENTITY_YAW;
                living.yBodyRot=living.yBodyRotO=ENTITY_YAW;
                living.yHeadRot=living.yHeadRotO=ENTITY_YAW;
                var camera=new Quaternionf().rotationX(-ENTITY_PITCH);
                var pose=new Quaternionf().rotationZ((float)Math.PI).mul(camera);
                // Rotate about the body's centre, fitting the projected bounds rather than
                // the unrotated height so wide animals also stay inside the cached icon.
                float height=living.getBbHeight();
                float horizontal=living.getBbWidth()*(float)Math.sqrt(2);
                float projectedHeight=height*(float)Math.cos(ENTITY_PITCH)
                    +horizontal*(float)Math.sin(ENTITY_PITCH);
                float scale=12f/Math.max(.5f,Math.max(horizontal,projectedHeight));
                var offset=pose.transform(new Vector3f(0,height/2,0)).negate();
                var dispatcher=mc.getEntityRenderDispatcher();
                var previousCamera=new Quaternionf(dispatcher.cameraOrientation());
                try {
                    InventoryScreen.renderEntityInInventory(graphics,8,8,scale,offset,pose,camera,living);
                } finally {
                    dispatcher.overrideCameraOrientation(previousCamera);
                }
            }
            graphics.flush();
            var pixels=new NativeImage(SIZE,SIZE,false);
            DynamicTexture dynamic = null;
            try {
                RenderSystem.bindTexture(target.getColorTextureId()); pixels.downloadTexture(0,false); pixels.flipY();
                dynamic=new DynamicTexture(pixels);
                snapshot = mc.getTextureManager().register("cargoverse_monitor",dynamic);
                return snapshot;
            } catch(RuntimeException | Error error) {
                if (dynamic != null) dynamic.close();
                else pixels.close();
                throw error;
            }
        } finally {
            try {
                try {
                    mc.renderBuffers().bufferSource().endBatch();
                } finally {
                    try {
                        target.destroyBuffers();
                    } finally {
                        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,framebuffer); RenderSystem.viewport(viewport[0],viewport[1],viewport[2],viewport[3]);
                        RenderSystem.restoreProjectionMatrix(); modelView.popMatrix(); RenderSystem.applyModelViewMatrix();
                        RenderSystem.setShaderColor(1,1,1,1); Lighting.setupFor3DItems();
                    }
                }
            } catch (RuntimeException | Error failure) {
                // A failed cleanup prevents the caller from accepting the snapshot.
                if (snapshot != null) mc.getTextureManager().release(snapshot);
                throw failure;
            }
        }
    }
    public static void clear() {
        // Pending/failed sources own no GPU resources. Empty-cache cleanup also runs
        // in CPU-only lifecycle tests before any render context has been created.
        if (!CACHE.isEmpty()) {
            RenderSystem.assertOnRenderThreadOrInit();
            CACHE.values().forEach(id -> Minecraft.getInstance().getTextureManager().release(id));
            CACHE.clear();
        }
        PENDING.clear();
        FAILED.clear();
    }
    private MonitorIconTextures() {}
}
