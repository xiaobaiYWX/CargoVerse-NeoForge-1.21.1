package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Keeps the connector's search animation active under Sodium's smart-animation tracking. */
@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, value = Dist.CLIENT)
public final class DockingConnectorAnimationCompat {
    private static final ResourceLocation SEARCH_TEXTURE = ResourceLocation.fromNamespaceAndPath(
        VsKubeBridgeMod.MOD_ID,
        "block/cargo_docking_connector/cargo_docking_connector_pair"
    );

    private static boolean sodiumApiResolved;
    private static Object sodiumSpriteUtil;
    private static Method markSpriteActive;

    private DockingConnectorAnimationCompat() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !resolveSodiumApi()) {
            return;
        }

        TextureAtlasSprite sprite = minecraft.getModelManager()
            .getAtlas(TextureAtlas.LOCATION_BLOCKS)
            .getSprite(SEARCH_TEXTURE);
        try {
            markSpriteActive.invoke(sodiumSpriteUtil, sprite);
        } catch (ReflectiveOperationException ignored) {
            sodiumSpriteUtil = null;
            markSpriteActive = null;
        }
    }

    private static boolean resolveSodiumApi() {
        if (sodiumApiResolved) {
            return sodiumSpriteUtil != null && markSpriteActive != null;
        }
        sodiumApiResolved = true;
        try {
            Class<?> apiClass = Class.forName("net.caffeinemc.mods.sodium.api.texture.SpriteUtil");
            Field instanceField = apiClass.getField("INSTANCE");
            sodiumSpriteUtil = instanceField.get(null);
            markSpriteActive = apiClass.getMethod("markSpriteActive", TextureAtlasSprite.class);
            return true;
        } catch (ReflectiveOperationException ignored) {
            sodiumSpriteUtil = null;
            markSpriteActive = null;
            return false;
        }
    }
}
