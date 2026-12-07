package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.network.CancelCargoTransferOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.ConfirmCargoTransferOrderPacket;
import cn.or15.cargoverse.client.gui.CargoGuiButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Lightweight in-place confirmation and number-transfer animation. */
public final class CargoTransferOrderScreen extends CargoScreen {
    public static final CargoTransferReplyState REPLIES = new CargoTransferReplyState();
    private static final String LANG = "screen.cargoverse.cargo_transfer.";
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFF9D927F;
    private static final int POSITIVE = 0xFF83C56A;
    private static final int NEGATIVE = 0xFFE6A15A;
    private static final int BAD = 0xFFE06C75;
    private static final long ANIMATION_MILLIS = 650L;

    private CargoTransferOrderPacket order;
    private Button confirmButton;
    private Button cancelButton;
    private boolean processing;
    private boolean finished;
    private boolean autoCloseReady;
    private boolean closed;
    private long animationStartedAt = -1L;

    public CargoTransferOrderScreen(CargoTransferOrderPacket order) {
        super(title(order));
        this.order = order;
        this.finished = order.phase() != CargoTransferOrderPacket.Phase.PREVIEW;
        if (order.phase() == CargoTransferOrderPacket.Phase.RESULT) {
            this.animationStartedAt = Util.getMillis();
        }
    }

    public boolean accepts(CargoTransferOrderPacket packet) {
        return !closed && packet != null && packet.token().equals(order.token())
            && packet.terminalPos().equals(order.terminalPos());
    }

    public void update(CargoTransferOrderPacket packet) {
        if (!accepts(packet) || finished) return;
        this.order = packet;
        this.processing = false;
        this.finished = packet.phase() != CargoTransferOrderPacket.Phase.PREVIEW;
        this.animationStartedAt = packet.phase()
            == CargoTransferOrderPacket.Phase.RESULT
            ? Util.getMillis() : -1L;
        updateButtons();
    }

    @Override
    protected void init() {
        var layout = layout();
        int left = (width - CargoTransferConfirmationLayout.WIDTH) / 2;
        int top = (height - layout.panelHeight()) / 2;
        confirmButton = new AtlasButton(left + 5, top + layout.actionY(), 81, 18, false);
        cancelButton = new AtlasButton(left + 231, top + layout.actionY() + 1, 18, 18, true);
        addWidget(confirmButton);
        addWidget(cancelButton);
        updateButtons();
    }

    private void confirm() {
        if (finished) {
            onClose();
            return;
        }
        if (processing || !order.confirmable()) return;
        processing = true;
        updateButtons();
        PacketDistributor.sendToServer(new ConfirmCargoTransferOrderPacket(
            order.terminalPos(), order.token()));
    }

    private void updateButtons() {
        if (confirmButton == null || cancelButton == null) return;
        confirmButton.setMessage(confirmLabel());
        confirmButton.active = finished || !processing && order.confirmable();
        cancelButton.visible = true;
        cancelButton.active = true;
    }

    private Component confirmLabel() {
        if (finished) return Component.translatable(LANG + "close");
        if (processing) return Component.translatable(LANG + "processing");
        return Component.translatable(LANG + (supply() ? "confirm_supply" : loading() ? "confirm_load" : "confirm_unload"));
    }

    @Override
    public void tick() {
        if (autoCloseReady && !closed) onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        // Vanilla applies its screen blur during this pass. It must run before
        // any panel content or it will blur everything drawn so far.
        super.render(graphics, mouseX, mouseY, partialTick);
        double progress = animationProgress();
        renderAtlas(graphics, mouseX, mouseY, partialTick, progress);
        // Leave the final values on screen for one rendered frame before closing.
        autoCloseReady = !supply() && progress >= 1.0D;
    }

    private void drawScaled(GuiGraphics graphics, Component text, float x, float y,
                            float scale, int color) {
        drawScaled(graphics, text, x, y, scale, color, false);
    }

    private void drawScaled(GuiGraphics graphics, Component text, float x, float y,
                            float scale, int color, boolean shadow) {
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(x, y, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, text, 0, 0, color, shadow);
        } finally {
            graphics.pose().popPose();
        }
    }

    private double animationProgress() {
        if (order.phase() != CargoTransferOrderPacket.Phase.RESULT
            || animationStartedAt < 0L) return 0.0D;
        double linear = Math.clamp((Util.getMillis()
            - animationStartedAt) / (double)ANIMATION_MILLIS, 0.0D, 1.0D);
        return 1.0D - Math.pow(1.0D - linear, 3.0D);
    }

    private double animated(double current, double delta, double progress) {
        return current + delta * progress;
    }

    private double remaining(double delta, double progress) {
        if (progress >= 0.9999D) return 0.0D;
        return delta * (1.0D - progress);
    }

    private String formatSignedWhole(double value) {
        long rounded = Math.round(value);
        if (rounded == 0L && order.phase()
            == CargoTransferOrderPacket.Phase.RESULT) return "";
        return (rounded > 0L ? "+" : "") + formatWhole(rounded);
    }

    private static String formatWhole(double value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    private static String formatDecimal(double value) {
        double rounded = Math.rint(value);
        return Math.abs(value - rounded) < 0.05D
            ? formatWhole(rounded)
            : String.format(Locale.ROOT, "%,.1f", value);
    }

    private static String formatMultiplier(double value) {
        return String.format(Locale.ROOT, "×%.2f", value);
    }

    @Override
    public void onClose() {
        dismiss();
        super.onClose();
    }

    @Override public void removed() {
        dismiss();
        super.removed();
    }

    private void dismiss() {
        if (closed) return;
        closed = true;
        REPLIES.dismiss(order.token());
        if (!finished && minecraft != null && minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new CancelCargoTransferOrderPacket(order.token()));
        }
    }

    private boolean loading() { return order.operation() == CargoTransferOrderPacket.Operation.LOAD; }

    private boolean supply() { return order.operation() == CargoTransferOrderPacket.Operation.SUPPLY; }
    private String transferQuantity() {
        String nativeQuantity = CargoSelectors.quantity(order.cargoGood(), order.transferredUnits());
        var kind = CargoSelectors.kind(order.cargoGood());
        if (kind == CargoKind.SOLID) return nativeQuantity;
        var measure = new CargoMeasure(kind.unit(), order.operationStep());
        return measure.operationQuantity(order.transferredUnits()) + " (" + nativeQuantity + ")";
    }


    private CargoTransferConfirmationLayout layout() {
        return supply() ? CargoTransferConfirmationLayout.SUPPLY : CargoTransferConfirmationLayout.LOADING;
    }

    private void renderAtlas(GuiGraphics g, int mouseX, int mouseY, float partialTick, double progress) {
        var layout = layout();
        int left = (width - CargoTransferConfirmationLayout.WIDTH) / 2;
        int top = (height - layout.panelHeight()) / 2;
        g.fill(0, 0, width, height, 0x99000000);
        g.blit(layout.atlas(), left, top, 0, 0, CargoTransferConfirmationLayout.WIDTH, layout.panelHeight(),
            CargoTransferConfirmationLayout.WIDTH, 256);
        drawFitted(g, title, left + 128, top + 3, 240, 0.85F, TEXT);
        ItemCargoIcon.render(g, order.cargoGood(), left + 20, top + 25, 48);
        drawFitted(g, ItemCargoKey.NONE.id().equals(ItemCargoKey.normalize(order.cargoGood()))
            ? Component.literal("---") : ItemCargoNames.name(order.cargoGood(), order.cargoName()),
            left + 45, top + 83, 73, 0.75F, TEXT);
        drawFitted(g, order.cargoGood().isBlank() ? Component.literal("---")
                : Component.translatable(LANG + (supply() ? "quantity_supply" : loading() ? "quantity_load" : "quantity_unload"), transferQuantity()),
            left + 45, top + 109, 74, 0.85F, TEXT);
        atlasMetric(g, left, top, 23, loading() ? "container_load" : "container_unload",
            formatWhole(animated(order.containerCurrent(), order.containerDelta(), progress))
                + " / " + formatWhole(order.containerMaximum()) + " " + cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit(),
            formatSignedWhole(remaining(order.containerDelta(), progress)), order.containerDelta());
        String mass = order.cargoGood().isBlank() ? "---" : formatDecimal(order.mass()) + " Kpg";
        if (supply()) {
            atlasMetric(g, left, top, 59, "supply_remaining",
                formatWhole(animated(order.thirdCurrent(), order.thirdDelta(), progress)) + " "
                    + cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit(),
                formatSignedWhole(remaining(order.thirdDelta(), progress)), order.thirdDelta());
            renderSupplyExperience(g, left, top, progress);
            drawScaled(g, Component.translatable(LANG + "supply_mass", mass), left + 98, top + 115, 0.65F, MUTED);
        } else {
            boolean acquisition = !loading() && order.thirdMetric() != CargoTransferOrderPacket.Metric.PLAYER_STOCK;
            boolean stock = order.thirdMetric() == CargoTransferOrderPacket.Metric.STOCK
                || order.thirdMetric() == CargoTransferOrderPacket.Metric.PLAYER_STOCK
                || order.thirdMetric() == CargoTransferOrderPacket.Metric.ACQUISITION_REMAINING;
            atlasMetric(g, left, top, 59, acquisition ? "acquisition_remaining" : "stock", stock
                    ? formatWhole(animated(order.thirdCurrent(), order.thirdDelta(), progress)) + " " + cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit() : "---",
                stock ? formatSignedWhole(remaining(order.thirdDelta(), progress)) : "---", order.thirdDelta());
            atlasMetric(g, left, top, 95, "wallet",
                formatWhole(animated(order.walletCurrent(), order.walletDelta(), progress)) + " " + order.currencyName(),
                formatSignedWhole(remaining(order.walletDelta(), progress)), order.walletDelta());
            boolean playerPoint = order.cargoGood().isBlank()
                || order.thirdMetric() == CargoTransferOrderPacket.Metric.PLAYER_STOCK;
            atlasDetail(g, left, top, 0, "market_short", playerPoint ? "---" : formatMultiplier(order.marketModifier()));
            atlasDetail(g, left, top, 1, "signed_short", playerPoint ? "---" : formatMultiplier(order.signedModifier()));
            atlasDetail(g, left, top, 2, loading() ? "mass_short" : "mass_unload_short", mass);
        }
        Component status = processing ? Component.translatable(LANG + "processing") : order.status();
        drawFitted(g, status, left + 158, top + layout.actionY() + 6, 132, 0.70F,
            order.phase() == CargoTransferOrderPacket.Phase.FAILURE || !order.confirmable() && !finished ? BAD : TEXT);
        confirmButton.render(g, mouseX, mouseY, partialTick);
        cancelButton.render(g, mouseX, mouseY, partialTick);
        if (!processing && inside(mouseX, mouseY, left + 91, top + layout.actionY(), 134, 19))
            g.renderTooltip(font, order.status(), mouseX, mouseY);
        if (cancelButton.isHovered())
            g.renderTooltip(font, closeLabel(), mouseX, mouseY);
        var fill = CargoTransferConfirmationLayout.SUPPLY_EXPERIENCE_FILL;
        var experience = order.manufacturerExperience();
        if (supply() && experience.available() && inside(mouseX, mouseY, left + fill.x(), top + 94, fill.width(), 15)) {
            String points = formatExperience(experience.current()) + " → " + formatExperience(experience.current() + experience.gain());
            g.renderTooltip(font, Component.translatable(LANG + "supply_experience_tooltip", experience.code(), points),
                mouseX, mouseY);
        }
    }

    private Component closeLabel() {
        return Component.translatable(LANG + switch (order.operation()) {
            case LOAD -> "force_close";
            case UNLOAD -> "force_close_unload";
            case SUPPLY -> "force_close_supply";
        });
    }

    private void renderSupplyExperience(GuiGraphics graphics, int left, int top, double progress) {
        var fill = CargoTransferConfirmationLayout.SUPPLY_EXPERIENCE_FILL;
        int x = left + fill.x();
        int y = top + fill.y();
        var experience = order.manufacturerExperience();
        drawScaled(graphics, Component.translatable(LANG + "supply_experience"), x, y - 8, 0.65F, MUTED);
        if (!experience.available()) {
            drawFitted(graphics, Component.literal("---"), x + 108, y - 8, 65, 0.65F, TEXT);
            return;
        }
        double current = animated(experience.current(), experience.gain(), progress);
        double increase = remaining(experience.gain(), progress);
        String value = formatExperience(current) + (experience.nextLevel() > 0
            ? " / " + formatExperience(experience.nextLevel()) : " " + Component.translatable(LANG + "maximum").getString());
        if (increase > 0) value += " (+" + formatExperience(increase) + ")";
        drawFitted(graphics, Component.literal(value), x + 101, y - 8, 77, 0.65F, TEXT);

        int filled = experiencePixels(current, experience.nextLevel(), fill.width());
        int projected = experiencePixels(experience.current() + experience.gain(), experience.nextLevel(), fill.width());
        if (projected == 0) return;
        var layout = CargoTransferConfirmationLayout.SUPPLY;
        graphics.blit(layout.atlas(), x, y, 0, CargoTransferConfirmationLayout.SUPPLY_EXPERIENCE_SOURCE_Y,
            projected, fill.height(), CargoTransferConfirmationLayout.WIDTH, 256);
        if (filled < projected) graphics.fill(x + filled, y, x + projected, y + fill.height(), 0x88000000);
    }

    private static int experiencePixels(double points, double nextLevel, int width) {
        if (nextLevel == 0) return width;
        return (int) Math.round(width * Math.clamp(points / nextLevel, 0.0D, 1.0D));
    }

    private static String formatExperience(double points) {
        if (points > 0 && points < 0.001) return "<0.001";
        return BigDecimal.valueOf(points).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private void atlasMetric(GuiGraphics g, int left, int top, int y, String key,
        String current, String delta, double originalDelta) {
        if (order.cargoGood().isBlank()) { current = "---"; delta = "---"; }
        drawScaled(g, Component.translatable(LANG + key), left + 102, top + y, 0.65F, MUTED);
        drawInBox(g, Component.literal(current), left, top,
            CargoTransferConfirmationLayout.metricValueBox(y), 0.85F, 0xFFFFFFFF);
        drawInBox(g, Component.literal(delta), left, top,
            CargoTransferConfirmationLayout.metricDeltaBox(y), 0.85F,
            originalDelta >= 0 ? POSITIVE : NEGATIVE);
    }

    private void atlasDetail(GuiGraphics g, int left, int top, int column, String key, String value) {
        Component label = Component.translatable(LANG + key);
        float labelScale = Math.min(0.65F, 76.0F / Math.max(1, font.width(label)));
        drawScaled(g, label, left + CargoTransferConfirmationLayout.detailLeft(column),
            top + layout().detailLabelY(), labelScale, MUTED);
        drawFitted(g, Component.literal(value), left + CargoTransferConfirmationLayout.detailCenter(column),
            top + layout().detailValueY(), 72, 0.85F, TEXT, true);
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private void drawFitted(GuiGraphics g, Component text, int centerX, int y, int maxWidth, float scale, int color) {
        drawFitted(g, text, centerX, y, maxWidth, scale, color, false);
    }

    private void drawFitted(GuiGraphics g, Component text, int centerX, int y, int maxWidth, float scale,
                            int color, boolean shadow) {
        float fitted = Math.min(scale, maxWidth / (float)Math.max(1, font.width(text)));
        drawScaled(g, text, centerX - font.width(text) * fitted / 2.0F, y, fitted, color, shadow);
    }

    private void drawInBox(GuiGraphics g, Component text, int left, int top,
                            CargoTransferConfirmationLayout.TextBox box, float scale, int color) {
        float fitted = Math.min(scale, (box.width() - 4) / (float)Math.max(1, font.width(text)));
        drawScaled(g, text, left + box.textX(font.width(text) * fitted),
            top + box.textY(font.lineHeight * fitted), fitted, color);
    }

    private final class AtlasButton extends CargoGuiButton {
        private final boolean close;
        AtlasButton(int x, int y, int w, int h, boolean close) {
            super(x, y, w, h, close ? closeLabel() : confirmLabel(),
                button -> { if (close) onClose(); else confirm(); });
            this.close = close;
        }
        @Override protected void renderFace(GuiGraphics g, int mx, int my, float partialTick) {
            if (!active) g.fill(getX(), getY(), getX() + width, getY() + height, 0x66000000);
            if (!close) drawFitted(g, getMessage(), getX() + width / 2,
                getY() + CargoTransferConfirmationLayout.CONFIRM_TEXT_Y, width - 4, 0.85F, TEXT, true);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component title(CargoTransferOrderPacket order) {
        return Component.translatable(LANG + switch (order.operation()) {
            case LOAD -> "title_load";
            case UNLOAD -> "title_unload";
            case SUPPLY -> "title_supply";
        });
    }
}
