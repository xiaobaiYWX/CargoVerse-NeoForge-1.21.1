package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.client.gui.SolidProgressBar;
import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

final class CargoTransferScreenSupport {
    static final int WIDTH = 413, HEIGHT = 233;
    static final int LEFT_X = 5, LEFT_W = 105, CENTER_X = 115, CENTER_W = 184, RIGHT_X = 304, RIGHT_W = 104;
    static final int TOP_Y = 18, STOCK_H = 105, DETAIL_Y = 127, DETAIL_H = 100, RIGHT_H = 209;
    static final int STOCK_ROW_H = 20, CONTAINER_ROW_H = 27;
    static final int STOCK_LIST_Y = TOP_Y + 7, STOCK_ROWS_VISIBLE = 5;
    static final int CONTAINER_LIST_Y = TOP_Y + 7, CONTAINER_ROWS_VISIBLE = 7;
    static final int PREVIEW_X = CENTER_X + 2, PREVIEW_Y = 14, PREVIEW_W = CENTER_W - 4, PREVIEW_H = 104;
    static final int PREVIEW_SCISSOR_H = PREVIEW_H + 5;
    // 4 logical pixels equal 20 physical pixels at the 5x GUI scale used for layout acceptance.
    static final int PREVIEW_MODEL_Y = PREVIEW_Y - 4;
    static final int TRANSACTION_STATUS_Y = 193;
    static final int TRANSACTION_CONTROL_Y = TOP_Y + RIGHT_H - 18;
    static final int SCROLLBAR_W = 4, SCROLLBAR_THUMB_H = 32;
    private static final SolidProgressBar STOCK_PROGRESS = new SolidProgressBar(
        70, 11, 0xFF2A160B, 0xFFD19A45, 0xFF8C5A2F);
    private static final SolidProgressBar MUTED_STOCK_PROGRESS = new SolidProgressBar(
        70, 11, 0xFF3A2411, 0xFF795B30, 0xFF4D321B);
    private static final ResourceLocation SCROLLER_BACKGROUND = ResourceLocation.withDefaultNamespace(
        "widget/scroller_background");
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("widget/scroller");

    private CargoTransferScreenSupport() {}

    static void renderStockRow(GuiGraphics graphics, Font font, String type, double current, double maximum,
                               int x, int y, boolean selected, boolean enabled) {
        if (selected) graphics.fill(x - 2, y - 3,
            LEFT_X + LEFT_W - 3, y + STOCK_ROW_H - 4, 0xCC315D91);
        TradePointCargoIconRenderer.render(graphics, type, x, y, 16);
        Component amount = Component.literal(CargoUnitFormatter.range(current, maximum));
        (enabled ? STOCK_PROGRESS : MUTED_STOCK_PROGRESS)
            .render(graphics, font, x + 19, y + 2, current, maximum, amount);
        if (!enabled) graphics.fill(x, y, x + 89, y + 16, 0x663A2411);
    }

    static Component renderGoodDetails(GuiGraphics graphics, Font font, MaterialView good,
                                           int x, int y, int mouseX, int mouseY) {
        if (good == null) {
            graphics.drawString(font, Component.translatable("screen.cargoverse.cargo_transfer.select_inventory"),
                x, y, 0xFF9A9187, false);
            return null;
        }
        graphics.drawString(font, Component.translatable("screen.cargoverse.cargo_transfer.unit_price",
            good.marketUnitPrice(), good.currencyName()), x, y, 0xFFF2E5D0, false);
        int delta = (int) Math.round((good.marketModifier() - 1.0D) * 100.0D);
        String arrow = delta > 0 ? "↑" : delta < 0 ? "↓" : "—";
        int deltaColor = delta > 0 ? 0xFFFF5555 : delta < 0 ? 0xFF55DD66 : 0xFFD8C9B4;
        graphics.drawString(font, Component.translatable("screen.cargoverse.cargo_transfer.market_delta",
            String.format(Locale.ROOT, "%+d%%%s", delta, arrow)), x, y + 11, deltaColor, false);
        graphics.drawString(font, Component.translatable("screen.cargoverse.cargo_transfer.unit_mass",
            formatDecimal(good.unitMass())), x, y + 22, 0xFFF2E5D0, false);
        graphics.drawString(font, Component.translatable("screen.cargoverse.cargo_transfer.requirements"),
            x, y + 33, 0xFFF2E5D0, false);
        List<String> affixes = CargoAffixHelper.parseAffixIds(good.affixIdsRaw());
        List<String> names = affixes.stream().map(CargoTransferScreenSupport::affixNameKey).toList();
        return CargoAffixIconRenderer.render(graphics, font,
            "",
            Component.translatable("screen.cargoverse.cargo_transfer.none").getString(),
            affixes, names, x, y + 42, mouseX, mouseY, 0xFFF2E5D0);
    }

    static void renderScrollBar(GuiGraphics graphics, int x, int y, int height,
                                int totalRows, int visibleRows, int scroll) {
        if (height <= 0) return;
        graphics.blitSprite(SCROLLER_BACKGROUND, x, y, SCROLLBAR_W, height);
        int thumbHeight = Math.min(height, SCROLLBAR_THUMB_H);
        int travel = Math.max(0, height - thumbHeight);
        int maximumScroll = Math.max(1, totalRows - visibleRows);
        int thumbY = y + Math.round(travel * Math.max(0, Math.min(scroll, maximumScroll)) / (float) maximumScroll);
        graphics.blitSprite(SCROLLER, x, thumbY, SCROLLBAR_W, thumbHeight);
    }

    static Component cargoName(String type) {
        String normalized = type == null ? "none" : CargoGood.normalize(type);
        return CargoGood.NONE.id().equals(normalized)
            ? Component.translatable("screen.cargoverse.cargo_transfer.empty")
            : cn.or15.cargoverse.client.CargoGoodNames.name(normalized);
    }

    static String affixNameKey(String id) {
        String path = id == null ? "" : id.substring(Math.max(0, id.indexOf(':') + 1));
        return "affix.cargoverse." + path + ".name";
    }

    static int parseQuantity(String text) {
        try { return Math.max(0, Integer.parseInt(text == null || text.isBlank() ? "0" : text)); }
        catch (RuntimeException ignored) { return 0; }
    }

    static String formatDecimal(double value) { return String.format(Locale.ROOT, "%.1f", Math.max(0.0D, value)); }

    record MaterialView(String cargoGood, int baseUnitPrice, String currencyName,
                        double marketModifier, double unitMass, String affixIdsRaw) {
        int marketUnitPrice() {
            double value = Math.max(0, baseUnitPrice) * Math.max(0.0D, marketModifier);
            return !Double.isFinite(value) || value <= 0.0D ? 0
                : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
        }
    }
}
