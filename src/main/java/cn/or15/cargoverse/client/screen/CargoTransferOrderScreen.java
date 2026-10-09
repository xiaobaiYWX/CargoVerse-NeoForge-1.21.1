package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.network.CancelCargoTransferOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.ConfirmCargoTransferOrderPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;
import java.util.List;

/** Lightweight in-place confirmation and number-transfer animation. */
public final class CargoTransferOrderScreen extends Screen {
    private static final String LANG = "screen.cargoverse.cargo_transfer.";
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 224;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFF9D927F;
    private static final int POSITIVE = 0xFF83C56A;
    private static final int NEGATIVE = 0xFFE6A15A;
    private static final int BAD = 0xFFE06C75;
    private static final int PROGRESS_EMPTY = 0xFF514C43;
    private static final float PRIMARY_TEXT_SCALE = 1.25F;
    private static final float DETAIL_LABEL_SCALE = 0.75F;
    private static final float DETAIL_VALUE_SCALE = 0.90F;
    private static final float FOOTNOTE_SCALE = 0.70F;
    private static final long ANIMATION_MILLIS = 650L;

    private CargoTransferOrderPacket order;
    private Button confirmButton;
    private Button cancelButton;
    private boolean processing;
    private boolean finished;
    private long animationStartedAt = -1L;

    public CargoTransferOrderScreen(CargoTransferOrderPacket order) {
        super(title(order));
        this.order = order;
        this.finished = order.phase() != CargoTransferOrderPacket.Phase.PREVIEW;
        if (order.phase() == CargoTransferOrderPacket.Phase.RESULT) {
            this.animationStartedAt = System.currentTimeMillis();
        }
    }

    public boolean accepts(CargoTransferOrderPacket packet) {
        return packet != null && packet.token().equals(order.token())
            && packet.terminalPos().equals(order.terminalPos());
    }

    public void update(CargoTransferOrderPacket packet) {
        if (!accepts(packet)) return;
        this.order = packet;
        this.processing = false;
        this.finished = packet.phase() != CargoTransferOrderPacket.Phase.PREVIEW;
        this.animationStartedAt = packet.phase()
            == CargoTransferOrderPacket.Phase.RESULT
            ? System.currentTimeMillis() : -1L;
        updateButtons();
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        this.confirmButton = Button.builder(confirmLabel(), button -> confirm())
            .pos(left + 16, top + 159).size(118, 18).build();
        this.cancelButton = Button.builder(Component.translatable(LANG + "cancel"),
            button -> onClose()).pos(left + 16, top + 184).size(118, 18).build();
        // Keep controls interactive but render them explicitly after the
        // vanilla background pass, together with the rest of this panel.
        addWidget(this.confirmButton);
        addWidget(this.cancelButton);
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
        cancelButton.visible = !finished;
        cancelButton.active = !processing;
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
        graphics.fill(0, 0, width, height, 0x99000000);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH,
            PANEL_HEIGHT);
        graphics.drawCenteredString(font, title, width / 2, top + 9, TEXT);
        graphics.fill(left + PANEL_WIDTH / 2, top + 27,
            left + PANEL_WIDTH / 2 + 1, top + 211, 0x335E5649);

        CargoGoodIcon.render(graphics, order.cargoGood(), left + 34,
            top + 30, 82);
        drawScaledCentered(graphics, Component.literal(order.cargoName()),
            left + 75, top + 116, PRIMARY_TEXT_SCALE, TEXT);
        drawScaledCentered(graphics, Component.translatable(
            LANG + (order.operation() == CargoTransferOrderPacket.Operation.LOAD
                ? "quantity_load" : "quantity_unload"),
            order.transferredUnits()), left + 75,
            top + 136, PRIMARY_TEXT_SCALE, TEXT);

        double progress = animationProgress();
        int metricX = left + 168;
        int metricRight = left + 284;
        boolean unloading = order.operation()
            == CargoTransferOrderPacket.Operation.UNLOAD;
        int metricStep = unloading ? 31 : 39;
        drawMetric(graphics, metricX, top + 34,
            Component.translatable(LANG + (order.operation()
                == CargoTransferOrderPacket.Operation.LOAD
                ? "container_load" : "container_unload")),
            formatWhole(animated(order.containerCurrent(),
                order.containerDelta(), progress)) + " / "
                + formatWhole(order.containerMaximum()),
            formatSignedWhole(remaining(order.containerDelta(), progress)),
            order.containerDelta(), metricRight);
        drawMetric(graphics, metricX, top + 34 + metricStep,
            Component.translatable(LANG + "wallet"),
            formatWhole(animated(order.walletCurrent(), order.walletDelta(),
            progress)) + " " + order.currencyName(),
            formatSignedWhole(remaining(order.walletDelta(), progress)),
            order.walletDelta(), metricRight);
        boolean unlimitedStock = order.thirdMetric()
            == CargoTransferOrderPacket.Metric.UNLIMITED_STOCK;
        int thirdY = top + 34 + metricStep * 2;
        if (unloading && order.thirdMetric()
            == CargoTransferOrderPacket.Metric.REPUTATION) {
            drawProgressMetric(graphics, metricX, thirdY, thirdLabel(),
                animated(order.thirdCurrent(), order.thirdDelta(), progress),
                order.thirdMaximum(), remaining(order.thirdDelta(), progress),
                order.thirdDelta(), metricRight);
        } else {
            drawMetric(graphics, metricX, thirdY, thirdLabel(),
                unlimitedStock
                    ? Component.translatable(LANG + "unlimited_stock").getString()
                    : formatDecimal(animated(order.thirdCurrent(), order.thirdDelta(),
                        progress)),
                unlimitedStock ? "" : formatSignedDecimal(remaining(
                    order.thirdDelta(), progress)), order.thirdDelta(), metricRight);
        }

        int detailsY = unloading ? top + 132 : top + 148;
        int detailStep = unloading ? 11 : 12;
        if (!unloading) {
            drawScaled(graphics, Component.translatable(LANG + "mass",
                formatDecimal(order.mass())), metricX, detailsY,
                FOOTNOTE_SCALE, MUTED);
        }
        if (unloading) {
            drawProgressMetric(graphics, metricX, detailsY,
                Component.translatable(LANG + "license_progress"),
                animated(order.licenseCurrent(), order.licenseDelta(), progress),
                order.licenseMaximum(), remaining(order.licenseDelta(), progress),
                order.licenseDelta(), metricRight);
            int priceY = detailsY + detailStep * 3;
            drawScaled(graphics, Component.translatable(LANG + "market_modifier",
                formatMultiplier(order.marketModifier())), metricX, priceY,
                FOOTNOTE_SCALE, MUTED);
            drawScaled(graphics, Component.translatable(LANG + "signed_modifier",
                formatMultiplier(order.signedModifier())), metricX,
                priceY + detailStep, FOOTNOTE_SCALE, MUTED);
            drawScaled(graphics, Component.translatable(LANG + "integrity",
                formatPercent(order.integrityRatio())), metricX,
                priceY + detailStep * 2, FOOTNOTE_SCALE, MUTED);
            drawScaled(graphics, Component.translatable(LANG
                + "trade_contribution",
                formatDecimal(order.tradePointContribution())),
                metricX, priceY + detailStep * 3, FOOTNOTE_SCALE, MUTED);
        } else {
            int priceY = detailsY + detailStep;
            drawScaled(graphics, Component.translatable(LANG + "market_modifier",
                formatMultiplier(order.marketModifier())), metricX, priceY,
                FOOTNOTE_SCALE, MUTED);
            drawScaled(graphics, Component.translatable(LANG + "signed_modifier",
                formatMultiplier(order.signedModifier())), metricX,
                priceY + detailStep, FOOTNOTE_SCALE, MUTED);
        }

        int statusColor = order.phase() == CargoTransferOrderPacket.Phase.FAILURE
            || !order.confirmable() && !finished ? BAD
            : order.phase() == CargoTransferOrderPacket.Phase.RESULT
                ? POSITIVE : MUTED;
        if (finished) {
            drawResultBox(graphics, left + 16, top + 184, 118, 24,
                order.status(), statusColor);
        } else if (!order.confirmable()) {
            drawScaledCentered(graphics, order.status(), left + 225,
                unloading ? top + 211 : top + 188,
                FOOTNOTE_SCALE, statusColor);
        }
        if (confirmButton != null) {
            confirmButton.render(graphics, mouseX, mouseY, partialTick);
        }
        if (cancelButton != null && cancelButton.visible) {
            cancelButton.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void drawMetric(GuiGraphics graphics, int x, int y,
                            Component label, String current, String delta,
                            double originalDelta, int right) {
        drawScaled(graphics, label, x, y, DETAIL_LABEL_SCALE, MUTED);
        drawScaled(graphics, Component.literal(current), x, y + 13,
            DETAIL_VALUE_SCALE, TEXT);
        if (!delta.isBlank()) {
            drawScaledRight(graphics, Component.literal(delta), right,
                y + 13, DETAIL_VALUE_SCALE,
                originalDelta >= 0.0D ? POSITIVE : NEGATIVE);
        }
    }

    private void drawProgressMetric(GuiGraphics graphics, int x, int y,
                                    Component label, double current,
                                    double maximum, double delta,
                                    double originalDelta, int right) {
        drawScaled(graphics, label, x, y, DETAIL_LABEL_SCALE, MUTED);
        String value = formatDecimal(current) + " / "
            + (maximum > 0.0D ? formatDecimal(maximum)
                : Component.translatable(LANG + "maximum").getString());
        drawScaled(graphics, Component.literal(value), x, y + 11,
            DETAIL_VALUE_SCALE, TEXT);
        String remaining = formatSignedDecimal(delta);
        if (!remaining.isBlank()) {
            drawScaledRight(graphics, Component.literal(remaining), right,
                y + 11, DETAIL_VALUE_SCALE,
                originalDelta >= 0.0D ? POSITIVE : NEGATIVE);
        }
        drawProgressBar(graphics, x, y + 23, right - x, 3, current, maximum);
    }

    private static void drawProgressBar(GuiGraphics graphics, int x, int y,
                                        int width, int height,
                                        double current, double maximum) {
        graphics.fill(x, y, x + width, y + height, PROGRESS_EMPTY);
        double ratio = maximum <= 0.0D ? 1.0D
            : Math.clamp(current / maximum, 0.0D, 1.0D);
        int filled = (int)Math.round(width * ratio);
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + height, POSITIVE);
        }
    }

    private void drawResultBox(GuiGraphics graphics, int x, int y,
                               int width, int height, Component message,
                               int color) {
        graphics.fill(x, y, x + width, y + height, 0x99242320);
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y, x + 1, y + height, color);
        graphics.fill(x + width - 1, y, x + width, y + height, color);
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(
            message, Math.max(1, Math.round((width - 8) / FOOTNOTE_SCALE)));
        int shown = Math.min(2, lines.size());
        for (int index = 0; index < shown; index++) {
            int lineWidth = Math.round(font.width(lines.get(index))
                * FOOTNOTE_SCALE);
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(x + width / 2.0F - lineWidth / 2.0F,
                    y + 5 + index * 8, 0.0F);
                graphics.pose().scale(FOOTNOTE_SCALE, FOOTNOTE_SCALE, 1.0F);
                graphics.drawString(font, lines.get(index), 0, 0, color, false);
            } finally {
                graphics.pose().popPose();
            }
        }
    }

    private void drawScaled(GuiGraphics graphics, Component text, int x, int y,
                            float scale, int color) {
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(x, y, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, text, 0, 0, color, false);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void drawScaledCentered(GuiGraphics graphics, Component text,
                                    int centerX, int y, float scale,
                                    int color) {
        int width = Math.round(font.width(text) * scale);
        drawScaled(graphics, text, centerX - width / 2, y, scale, color);
    }

    private void drawScaledRight(GuiGraphics graphics, Component text,
                                 int right, int y, float scale, int color) {
        int width = Math.round(font.width(text) * scale);
        drawScaled(graphics, text, right - width, y, scale, color);
    }

    private Component thirdLabel() {
        return Component.translatable(LANG + switch (order.thirdMetric()) {
            case STOCK -> "stock";
            case UNLIMITED_STOCK -> "stock";
            case REPUTATION -> "reputation";
            case TRADE_POINT_CONTRIBUTION -> "trade_point_contribution";
        });
    }

    private double animationProgress() {
        if (order.phase() != CargoTransferOrderPacket.Phase.RESULT
            || animationStartedAt < 0L) return 0.0D;
        double linear = Math.clamp((System.currentTimeMillis()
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

    private static String formatPercent(double value) {
        return String.format(Locale.ROOT, "%.0f%%", value * 100.0D);
    }

    @Override
    public void onClose() {
        if (processing) return;
        if (!finished) {
            PacketDistributor.sendToServer(new CancelCargoTransferOrderPacket(
                order.token()));
        }
        super.onClose();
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
