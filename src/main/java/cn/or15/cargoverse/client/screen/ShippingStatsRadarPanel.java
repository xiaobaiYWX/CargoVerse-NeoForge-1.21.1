package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoMassFormatter;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.trade.PlayerShippingStatsSavedData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

final class ShippingStatsRadarPanel {
    private static final int CENTER_X = ShippingTerminalLayout.VEHICLE_X + ShippingTerminalLayout.VEHICLE_W / 2 - 5;
    private static final int CENTER_Y = ShippingTerminalLayout.VEHICLE_Y + 72;
    private static final int RADIUS = 41;

    void render(GuiGraphics graphics, Font font, PlayerShippingStatsSavedData.Snapshot stats, PlayerProfileDefinition.RadarChart config) {
        centered(graphics, font, text("stats.shipping_count"), CENTER_X, ShippingTerminalLayout.VEHICLE_Y + 19, 0x9CD7FF);
        centered(graphics, font, String.valueOf(stats.shippingCount()), CENTER_X, ShippingTerminalLayout.VEHICLE_Y + 30, 0xCDEBFF);
        centered(graphics, font, text("stats.earned_amount"), ShippingTerminalLayout.VEHICLE_X + 36, ShippingTerminalLayout.VEHICLE_Y + 57, 0xFFD36A);
        centered(graphics, font, String.valueOf(stats.earnedAmount()), ShippingTerminalLayout.VEHICLE_X + 36, ShippingTerminalLayout.VEHICLE_Y + 68, 0xFFE6A6);
        centered(graphics, font, text("stats.total_weight"), ShippingTerminalLayout.VEHICLE_X + ShippingTerminalLayout.VEHICLE_W - 48, ShippingTerminalLayout.VEHICLE_Y + 57, 0xB7E27E);
        centered(graphics, font, CargoMassFormatter.format(stats.totalWeight()), ShippingTerminalLayout.VEHICLE_X + ShippingTerminalLayout.VEHICLE_W - 48, ShippingTerminalLayout.VEHICLE_Y + 68, 0xD8F0B3);
        centered(graphics, font, text("stats.average_integrity"), ShippingTerminalLayout.VEHICLE_X + 56, ShippingTerminalLayout.VEHICLE_Y + 111, 0x85E6B8);
        centered(graphics, font, Math.round(stats.averageIntegrityRatio() * 100.0D) + "%", ShippingTerminalLayout.VEHICLE_X + 56, ShippingTerminalLayout.VEHICLE_Y + 122, 0xBDF4D9);
        centered(graphics, font, text("stats.carrier_time"), ShippingTerminalLayout.VEHICLE_X + ShippingTerminalLayout.VEHICLE_W - 67, ShippingTerminalLayout.VEHICLE_Y + 111, 0xD6B0FF);
        centered(graphics, font, formatTime(stats.carrierTicks()), ShippingTerminalLayout.VEHICLE_X + ShippingTerminalLayout.VEHICLE_W - 67, ShippingTerminalLayout.VEHICLE_Y + 122, 0xE8D7FF);
        for (int ring = 1; ring <= 4; ring++) polygon(graphics, RADIUS * ring / 4, 0x665C462A);
        for (int i = 0; i < 5; i++) { int[] p = point(i, RADIUS); line(graphics, CENTER_X, CENTER_Y, p[0], p[1], 0x885C462A); }
        values(graphics, normalized(stats, config));
    }

    private void polygon(GuiGraphics g, int radius, int color) {
        int[] previous = point(4, radius);
        for (int i = 0; i < 5; i++) { int[] current = point(i, radius); line(g, previous[0], previous[1], current[0], current[1], color); previous = current; }
    }

    private void values(GuiGraphics g, double[] values) {
        int[] previous = valuePoint(4, values);
        for (int i = 0; i < 5; i++) { int[] current = valuePoint(i, values); line(g, previous[0], previous[1], current[0], current[1], 0xFFE6C66F); g.fill(current[0] - 1, current[1] - 1, current[0] + 2, current[1] + 2, 0xFFFFE6A3); previous = current; }
    }

    private double[] normalized(PlayerShippingStatsSavedData.Snapshot stats, PlayerProfileDefinition.RadarChart config) {
        if (stats.shippingCount() <= 0) return new double[5];
        return new double[] { grow(stats.shippingCount(), config.shippingCountK()), grow(stats.totalWeight(), config.totalWeightK()),
            grow(stats.carrierTicks(), config.carrierTimeKTicks()), Mth.clamp(stats.integrityScore(), 0, 1), grow(stats.earnedAmount(), config.earnedAmountK()) };
    }

    private double grow(double value, double k) { double safe = Math.max(0, value); return safe / (safe + Math.max(1, k)); }
    private int[] valuePoint(int index, double[] values) { return point(index, (int) Math.round(RADIUS * Mth.clamp(values[index], 0, 1))); }
    private int[] point(int index, int radius) { double angle = Math.toRadians(-90 + index * 72); return new int[] { CENTER_X + (int) Math.round(Math.cos(angle) * radius), CENTER_Y + (int) Math.round(Math.sin(angle) * radius) }; }
    private void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) { int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)); if (steps == 0) { g.fill(x0, y0, x0 + 1, y0 + 1, color); return; } for (int i = 0; i <= steps; i++) { int x = x0 + (x1 - x0) * i / steps, y = y0 + (y1 - y0) * i / steps; g.fill(x, y, x + 1, y + 1, color); } }
    private void centered(GuiGraphics g, Font f, String value, int x, int y, int color) { CargoCompactText.centered(g, f, value, x, y, color, false); }
    private String formatTime(long ticks) { if (ticks <= 0) return "00:00"; long seconds = ticks / 20, minutes = seconds / 60; return minutes < 100 ? String.format(Locale.ROOT, "%02d:%02d", minutes, seconds % 60) : String.format(Locale.ROOT, "%dh%02d", minutes / 60, minutes % 60); }
    private static String text(String key) { return Component.translatable("screen.cargoverse.shipping_terminal." + key).getString(); }
}
