package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.Objects;

/** Consumes the nearest instrument hit and draws its information beside the crosshair. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class InstrumentHoverHud {
    private static Candidate pending;

    static synchronized void offer(InstrumentInfo info, double distanceSquared) {
        Objects.requireNonNull(info, "info");
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0D) return;
        if (pending == null || distanceSquared < pending.distanceSquared()) {
            pending = new Candidate(info, distanceSquared);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Candidate candidate = consume();
        Minecraft minecraft = Minecraft.getInstance();
        if (candidate == null || minecraft.player == null
            || minecraft.screen != null || minecraft.options.hideGui) return;
        draw(event.getGuiGraphics(), minecraft.font, candidate.info());
    }

    static synchronized Candidate consume() {
        Candidate result = pending;
        pending = null;
        return result;
    }

    static HudLayout layout(Font font, InstrumentInfo info) {
        Objects.requireNonNull(font, "font");
        Objects.requireNonNull(info, "info");
        FormattedCharSequence title = info.title().getVisualOrderText();
        return new HudLayout(title, font.width(title), 6 + font.lineHeight + 1);
    }

    private static void draw(GuiGraphics graphics, Font font,
                             InstrumentInfo info) {
        HudLayout layout = layout(font, info);
        int x = graphics.guiWidth() / 2 + 12;
        int y = graphics.guiHeight() / 2 + 12;
        if (x + layout.width() + 10 > graphics.guiWidth()) {
            x = graphics.guiWidth() / 2 - layout.width() - 18;
        }
        if (y + layout.height() + 4 > graphics.guiHeight()) {
            y = graphics.guiHeight() / 2 - layout.height() - 12;
        }
        graphics.fill(x - 4, y - 4, x + layout.width() + 6,
            y + layout.height(), 0xCC101014);
        graphics.fill(x - 4, y - 4, x - 2,
            y + layout.height(), CargoUiPalette.ACCENT);
        graphics.drawString(font, layout.title(), x, y, CargoUiPalette.ACCENT, false);
    }

    record Candidate(InstrumentInfo info, double distanceSquared) {
    }

    record HudLayout(FormattedCharSequence title, int width, int height) {
    }

    private InstrumentHoverHud() {
    }
}
