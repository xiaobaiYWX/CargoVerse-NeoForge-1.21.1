package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.preview.CargoPreviewMeshes;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonAnimations;
import cn.or15.cargoverse.client.worldui.button.WorldUiToggleAnimations;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Session cleanup and idle expiry run even when the player looks away from all UI blocks. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class WorldUiCacheLifecycle {
    public static final ResourceManagerReloadListener RELOAD_LISTENER = resources -> clearResources();
    private static WeakReference<ClientLevel> previous = new WeakReference<>(null);
    private static int ticks;

    @SubscribeEvent public static void beginFrame(RenderFrameEvent.Pre event) {
        cn.or15.cargoverse.client.gui.instrument.MonitorIconTextures.beginFrame();
        WorldUiHoverResolver.beginFrame(event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        cn.or15.cargoverse.client.screen.CargoTransferOrderScreen.REPLIES.clear();
        clearWorld();
        previous = new WeakReference<>(null);
        ticks = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (previous.get() != level) {
            clearWorld();
            previous = new WeakReference<>(level);
            ticks = 0;
        } else if (++ticks >= 20) {
            ticks = 0;
            InstrumentStateCache.maintainAll(false);
            WorldUiButtonAnimations.prune();
            WorldUiToggleAnimations.prune();
        }
        CargoPreviewMeshes.tick();
    }

    /** Asset-derived data is invalidated without restarting otherwise valid animations. */
    private static void clearResources() {
        cn.or15.cargoverse.client.gui.instrument.MonitorIconTextures.clear();
        WorldUiSurfaceGeometry.clear();
        WorldUiTextCache.clear();
        WorldUiHoverResolver.clear();
        CargoPreviewMeshes.clear();
    }

    private static void clearWorld() {
        clearResources();
        InstrumentStateCache.maintainAll(true);
        WorldUiButtonAnimations.clear();
        WorldUiToggleAnimations.clear();
    }

    private WorldUiCacheLifecycle() {}
}
