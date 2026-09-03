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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Consumes the nearest instrument hit and draws its information beside the crosshair. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class InstrumentHoverHud {
    static final int MAX_TEXT_WIDTH = 180;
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
        List<FormattedCharSequence> description = info.description().getString().isBlank()
            ? List.of() : font.split(info.description(), MAX_TEXT_WIDTH);
        List<FormattedCharSequence> lines = new ArrayList<>(description.size() + 1);
        lines.add(info.title().getVisualOrderText());
        lines.addAll(description);
        int width = 0;
        for (FormattedCharSequence line : lines) {
            width = Math.max(width, font.width(line));
        }
        int height = 6 + lines.size() * (font.lineHeight + 1);
        return new HudLayout(List.copyOf(lines), Math.min(MAX_TEXT_WIDTH, width), height);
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
        for (int index = 0; index < layout.lines().size(); index++) {
            graphics.drawString(font, layout.lines().get(index), x,
                y + index * (font.lineHeight + 1),
                index == 0 ? CargoUiPalette.ACCENT
                    : CargoUiPalette.DEFAULT_TEXT, false);
        }
    }

    record Candidate(InstrumentInfo info, double distanceSquared) {
    }

    record HudLayout(List<FormattedCharSequence> lines, int width, int height) {
    }

    private InstrumentHoverHud() {
    }
}
