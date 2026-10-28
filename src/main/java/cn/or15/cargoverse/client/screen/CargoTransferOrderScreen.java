package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.network.CancelCargoTransferOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.ConfirmCargoTransferOrderPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/** Lightweight in-place confirmation and number-transfer animation. */
public final class CargoTransferOrderScreen extends Screen {
    public static final CargoTransferReplyState REPLIES = new CargoTransferReplyState();
    private static final ResourceLocation LOAD_ATLAS = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/cargo_loading_confirmation.png");
    private static final ResourceLocation UNLOAD_ATLAS = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/cargo_unloading_confirmation.png");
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
        cancelButton = new AtlasButton(left + 232, top + layout.actionY() + 1, 17, 18, true);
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
        return Component.translatable(LANG + (order.operation()
            == CargoTransferOrderPacket.Operation.LOAD
            ? "confirm_load" : "confirm_unload"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        // Vanilla applies its screen blur during this pass. It must run before
        // any panel content or it will blur everything drawn so far.
        super.render(graphics, mouseX, mouseY, partialTick);
        renderAtlas(graphics, mouseX, mouseY, partialTick);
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

    private String formatSignedDecimal(double value) {
        if (Math.abs(value) < 0.05D && order.phase()
            == CargoTransferOrderPacket.Phase.RESULT) return "";
        return (value > 0.0D ? "+" : "") + formatDecimal(value);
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

    private CargoTransferConfirmationLayout layout() {
        return loading() ? CargoTransferConfirmationLayout.LOADING : CargoTransferConfirmationLayout.UNLOADING;
    }

    private void renderAtlas(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        var layout = layout();
        int left = (width - CargoTransferConfirmationLayout.WIDTH) / 2;
        int top = (height - layout.panelHeight()) / 2;
        ResourceLocation atlas = loading() ? LOAD_ATLAS : UNLOAD_ATLAS;
        g.fill(0, 0, width, height, 0x99000000);
        // Keep the fill sprite below the unloading panel out of the background.
        g.blit(atlas, left, top, 0, 0, CargoTransferConfirmationLayout.WIDTH, layout.panelHeight(),
            CargoTransferConfirmationLayout.WIDTH, layout.atlasHeight());
        drawFitted(g, title, left + 128, top + 3, 240, 0.85F, TEXT);
        ItemCargoIcon.render(g, order.cargoGood(), left + 20, top + 25, 48);
        drawFitted(g, Component.literal(order.cargoName().isBlank() ? "---" : order.cargoName()),
            left + 45, top + 83, 73, 0.75F, TEXT);
        drawFitted(g, order.cargoGood().isBlank() ? Component.literal("---")
                : Component.translatable(LANG + (loading() ? "quantity_load" : "quantity_unload"), new cn.or15.cargoverse.cargo.content.CargoMeasure(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit(),order.operationStep()).operationQuantity(order.transferredUnits())+" ("+cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(order.cargoGood(),order.transferredUnits())+")"),
            left + 45, top + 109, 74, 0.85F, TEXT);
        double progress = animationProgress();
        atlasMetric(g, left, top, 23, loading() ? "container_load" : "container_unload",
            formatWhole(animated(order.containerCurrent(), order.containerDelta(), progress))
                + " / " + formatWhole(order.containerMaximum()) + " " + cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit(),
            formatSignedWhole(remaining(order.containerDelta(), progress)), order.containerDelta());
        if (loading()) {
            boolean stock = order.thirdMetric() == CargoTransferOrderPacket.Metric.STOCK
                || order.thirdMetric() == CargoTransferOrderPacket.Metric.PLAYER_STOCK;
            atlasMetric(g, left, top, 59, "stock", stock
                    ? formatWhole(animated(order.thirdCurrent(), order.thirdDelta(), progress)) + " " + cn.or15.cargoverse.cargo.content.CargoSelectors.kind(order.cargoGood()).unit() : "---",
                stock ? formatSignedWhole(remaining(order.thirdDelta(), progress)) : "---", order.thirdDelta());
        } else {
            // This is the transaction's contribution, not a fabricated cumulative total.
            atlasMetric(g, left, top, 59, "trade_point_contribution",
                formatDecimal(order.tradePointContribution()), "", order.tradePointContribution());
        }
        atlasMetric(g, left, top, 95, "wallet",
            formatWhole(animated(order.walletCurrent(), order.walletDelta(), progress)) + " " + order.currencyName(),
            formatSignedWhole(remaining(order.walletDelta(), progress)), order.walletDelta());
        boolean playerPoint = order.cargoGood().isBlank()
            || order.thirdMetric() == CargoTransferOrderPacket.Metric.PLAYER_STOCK;
        atlasDetail(g, left, top, 0, "market_short", playerPoint ? "---" : formatMultiplier(order.marketModifier()));
        atlasDetail(g, left, top, 1, "signed_short", playerPoint ? "---" : formatMultiplier(order.signedModifier()));
        atlasDetail(g, left, top, 2, loading() ? "mass_short" : "mass_unload_short",
            order.cargoGood().isBlank() ? "---" : formatDecimal(order.mass()) + " Kpg");
        if (!loading()) {
            atlasProgress(g, left, top, CargoTransferConfirmationLayout.LICENSE_BAR_Y,
                "license_progress", order.licenseCurrent(), order.licenseMaximum(), order.licenseDelta(),
                progress, !order.cargoGood().isBlank(), mouseX, mouseY);
            atlasProgress(g, left, top, CargoTransferConfirmationLayout.REPUTATION_BAR_Y,
                "reputation", order.thirdCurrent(), order.thirdMaximum(), order.thirdDelta(),
                progress, order.thirdMetric() == CargoTransferOrderPacket.Metric.REPUTATION
                    && !order.cargoGood().isBlank(), mouseX, mouseY);
        }
        Component status = processing ? Component.translatable(LANG + "processing") : order.status();
        drawFitted(g, status, left + 158, top + layout.actionY() + 6, 132, 0.70F,
            order.phase() == CargoTransferOrderPacket.Phase.FAILURE || !order.confirmable() && !finished ? BAD : TEXT);
        confirmButton.render(g, mouseX, mouseY, partialTick);
        cancelButton.render(g, mouseX, mouseY, partialTick);
        if (!processing && inside(mouseX, mouseY, left + 91, top + layout.actionY(), 134, 19))
            g.renderTooltip(font, order.status(), mouseX, mouseY);
        if (cancelButton.isHovered())
            g.renderTooltip(font, Component.translatable(LANG + (loading() ? "force_close" : "force_close_unload")), mouseX, mouseY);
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

    private void atlasProgress(GuiGraphics g, int left, int top, int barY, String key,
        double current, double maximum, double delta, double progress, boolean available, int mouseX, int mouseY) {
        int x = left + CargoTransferConfirmationLayout.PROGRESS_X;
        int y = top + barY;
        int textY = top + CargoTransferConfirmationLayout.progressTextY(barY);
        drawScaled(g, Component.translatable(LANG + key), left + 36, textY, 0.65F, TEXT);
        String value = available ? formatDecimal(animated(current, delta, progress)) + " / "
            + (maximum > 0 ? formatDecimal(maximum) : Component.translatable(LANG + "maximum").getString())
            : "---";
        if (available) {
            String gain = formatSignedDecimal(remaining(delta, progress));
            if (!gain.isBlank()) value += " (" + gain + ")";
        }
        drawFitted(g, Component.literal(value), left + 174, textY, 88, 0.65F, TEXT);
        if (available) {
            int filled = CargoTransferConfirmationLayout.filledPixels(animated(current, delta, progress), maximum);
            if (filled > 0) {
                // Crop the full-width fill; do not stretch the gradient as progress changes.
                g.blit(UNLOAD_ATLAS, x, y, 0, CargoTransferConfirmationLayout.FILL_SOURCE_Y,
                    filled, CargoTransferConfirmationLayout.PROGRESS_HEIGHT, 256, 256);
            }
        }
        if (inside(mouseX, mouseY, left + 35, textY, 186, y + 6 - textY)) {
            g.renderTooltip(font, Component.translatable(LANG + key).append(": ").append(value),
                mouseX, mouseY);
        }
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

    private final class AtlasButton extends Button {
        private final boolean close;
        AtlasButton(int x, int y, int w, int h, boolean close) {
            super(x, y, w, h, Component.translatable(LANG + (close
                    ? loading() ? "force_close" : "force_close_unload"
                    : loading() ? "confirm_load" : "confirm_unload")),
                button -> { if (close) onClose(); else confirm(); }, DEFAULT_NARRATION);
            this.close = close;
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
            if (!active) g.fill(getX(), getY(), getX() + width, getY() + height, 0x66000000);
            if (isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, TEXT);
            if (!close) drawFitted(g, getMessage(), getX() + width / 2,
                getY() + CargoTransferConfirmationLayout.CONFIRM_TEXT_Y, width - 4, 0.85F, TEXT, true);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component title(CargoTransferOrderPacket order) {
        return Component.translatable(LANG + (order.operation()
            == CargoTransferOrderPacket.Operation.LOAD
            ? "title_load" : "title_unload"));
    }
}
