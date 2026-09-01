package cn.or15.cargoverse.client.worldui.slider;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.network.UpdateWorldUiSliderPacket;
import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Captures horizontal mouse travel while use is held after server approval. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class WorldUiSliderDragController {
    private static final double MAX_MOUSE_DELTA_PER_TICK = 40.0D;
    private static Session session;

    public static void begin(WorldUiSliderSessionPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        session = new Session(packet.token(), packet.normalized(),
            packet.dragPixelsForFullRange(), minecraft.mouseHandler.xpos());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Session active = session;
        if (active == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
            || minecraft.screen != null || !minecraft.options.keyUse.isDown()) {
            finish(active);
            return;
        }
        double mouseX = minecraft.mouseHandler.xpos();
        double delta = Math.max(-MAX_MOUSE_DELTA_PER_TICK,
            Math.min(MAX_MOUSE_DELTA_PER_TICK,
                mouseX - active.lastMouseX()));
        double normalized = clamp01(active.normalized()
            + delta / active.dragPixelsForFullRange());
        session = active.advance(normalized, mouseX);
        // One sample per client tick also acts as the held-session heartbeat.
        PacketDistributor.sendToServer(new UpdateWorldUiSliderPacket(
            active.token(), normalized, false));
    }

    /** Owns the use binding while dragging so vanilla cannot repeat-use blocks. */
    @SubscribeEvent
    public static void onInteractionKeyMapping(
        InputEvent.InteractionKeyMappingTriggered event) {
        if (session == null || !event.isUseItem()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    private static void finish(Session active) {
        PacketDistributor.sendToServer(new UpdateWorldUiSliderPacket(
            active.token(), active.normalized(), true));
        session = null;
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private record Session(long token, double normalized,
                           double dragPixelsForFullRange,
                           double lastMouseX) {
        private Session advance(double nextNormalized, double nextMouseX) {
            return new Session(this.token, nextNormalized,
                this.dragPixelsForFullRange, nextMouseX);
        }
    }

    private WorldUiSliderDragController() {
    }
}
