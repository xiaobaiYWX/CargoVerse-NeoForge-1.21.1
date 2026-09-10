package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Vector3f;

/** End-portal palette on the surface and inside the fluid. */
public final class VoidMixtureClientExtensions implements IClientFluidTypeExtensions {
    private static final ResourceLocation STILL = texture("block/void_mixture_still");
    private static final ResourceLocation FLOW = texture("block/void_mixture_flow");
    // Screen overlays use a full texture path, not a block-atlas sprite ID.
    private static final ResourceLocation SUBMERGED = texture("textures/misc/void_mixture_underwater.png");

    @Override
    public ResourceLocation getStillTexture() {
        return STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return FLOW;
    }

    @Override
    public ResourceLocation getOverlayTexture() {
        return STILL;
    }

    @Override
    public int getTintColor() {
        // Preserve the authored black, teal and pale green starfield.
        return 0xFFFFFFFF;
    }

    @Override
    public ResourceLocation getRenderOverlayTexture(Minecraft minecraft) {
        // NeoForge applies the normal first-person fluid overlay only while
        // immersed. Its translucent blend tints nearby geometry as well as fog.
        return SUBMERGED;
    }

    @Override
    public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level,
                                  int renderDistance, float darkenWorldAmount, Vector3f fluidFogColor) {
        return new Vector3f(6 / 255.0F, 26 / 255.0F, 24 / 255.0F);
    }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance,
                                float partialTick, float nearDistance, float farDistance, FogShape shape) {
        // These hooks are scoped by NeoForge to the fluid at the camera. Keep
        // any shorter visibility imposed by blindness or the render distance.
        RenderSystem.setShaderFogStart(Math.min(nearDistance, 0.25F));
        RenderSystem.setShaderFogEnd(Math.min(farDistance, 12.0F));
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }
}
