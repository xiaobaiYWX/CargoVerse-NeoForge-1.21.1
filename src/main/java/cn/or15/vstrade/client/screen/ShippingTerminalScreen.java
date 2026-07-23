package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.client.preview.CargoStructurePreview;
import cn.or15.vstrade.menu.ShippingTerminalMenu;
import cn.or15.vstrade.network.TriggerShippingTerminalDeletePacket;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.trade.PlayerShippingStatsSavedData;
import cn.or15.vstrade.trade.ShippingStatsConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ShippingTerminalScreen extends AbstractContainerScreen<ShippingTerminalMenu> {
    private static final int BG_WIDTH = 620;
    private static final int BG_HEIGHT = 340;
    private static final String LANG = "screen.cargoverse.shipping_terminal.";

    private static final ResourceLocation LICENSE_S = texture("license_s");
    private static final ResourceLocation LICENSE_M = texture("license_m");
    private static final ResourceLocation LICENSE_L = texture("license_l");
    private static final ResourceLocation LICENSE_X = texture("license_x");
    private static final ResourceLocation LICENSE_XL = texture("license_xl");
    private static final int LICENSE_X_POS = 10;
    private static final int LICENSE_Y_POS = 8;
    private static final int LICENSE_SIZE = 60;
    private static final int PROGRESS_X = 82;
    private static final int PROGRESS_Y = 34;
    private static final int PROGRESS_W = 214;
    private static final int PROGRESS_H = 18;
    private static final int VEHICLE_X = 10;
    private static final int VEHICLE_Y = 76;
    private static final int VEHICLE_W = 292;
    private static final int VEHICLE_H = 216;
    private static final int MODEL_X = 310;
    private static final int MODEL_Y = 8;
    private static final int MODEL_W = 178;
    private static final int MODEL_H = 180;
    private static final int INFO_X = 310;
    private static final int INFO_Y = 196;
    private static final int INFO_W = 178;
    private static final int INFO_H = 96;
    private static final int LIST_X = 493;
    private static final int LIST_Y = 8;
    private static final int LIST_W = 112;
    private static final int LIST_H = 288;
    private static final int MODEL_PAD_X = 10;
    private static final int MODEL_PAD_Y = 10;
    private static final int INFO_PAD_X = 8;
    private static final int INFO_PAD_Y = 12;
    private static final int LIST_PAD_X = 7;
    private static final int LIST_PAD_Y = 12;
    private static final int ROW_H = 44;
    private static final int RADAR_OFFSET_X = -8;
    private static final int RADAR_OFFSET_Y = -10;
    private static final int RADAR_CENTER_X = VEHICLE_X + VEHICLE_W / 2 + RADAR_OFFSET_X;
    private static final int RADAR_CENTER_Y = VEHICLE_Y + 118 + RADAR_OFFSET_Y;
    private static final int RADAR_RADIUS = 62;
    private final List<ShippingTerminalMenu.CargoEntry> entries = new ArrayList<>();
    private Button deleteButton;
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private SortMode sortMode = SortMode.STATUS;
    private String feedbackMessage = "";
    private boolean feedbackSuccess = true;
    private long pendingDeleteCargoBoxId = -1L;

    public ShippingTerminalScreen(ShippingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        CaroverseGuiScaleGuard.acquire(BG_WIDTH, BG_HEIGHT);
        this.imageWidth = BG_WIDTH;
        this.imageHeight = BG_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void removed() {
        super.removed();
        CaroverseGuiScaleGuard.release();
    }

    @Override
    protected void init() {
        super.init();
        rebuildEntries();
        int x = this.leftPos;
        int y = this.topPos;
        addRenderableWidget(Button.builder(tr("button.sort_status"), button -> setSortMode(SortMode.STATUS))
            .pos(x + 500, y + 300).size(54, 18).build());
        addRenderableWidget(Button.builder(tr("button.sort_price"), button -> setSortMode(SortMode.PRICE))
            .pos(x + 558, y + 300).size(54, 18).build());
        addRenderableWidget(Button.builder(tr("button.sort_type"), button -> setSortMode(SortMode.TYPE))
            .pos(x + 500, y + 321).size(54, 18).build());
        addRenderableWidget(Button.builder(tr("button.sort_level"), button -> setSortMode(SortMode.LEVEL))
            .pos(x + 558, y + 321).size(54, 18).build());
        this.deleteButton = addRenderableWidget(Button.builder(tr("button.delete_cargo"), button -> deleteSelectedCargo())
            .pos(x + INFO_X, y + 300).size(178, 20).build());
        updateDeleteButton();
    }

    private void setSortMode(SortMode sortMode) {
        this.sortMode = sortMode == null ? SortMode.STATUS : sortMode;
        rebuildEntries();
    }

    private void rebuildEntries() {
        this.entries.clear();
        this.entries.addAll(this.menu.getEntries());
        Comparator<ShippingTerminalMenu.CargoEntry> comparator = switch (this.sortMode) {
            case STATUS -> Comparator.comparing(ShippingTerminalMenu.CargoEntry::status).thenComparing(ShippingTerminalMenu.CargoEntry::cargoBoxId);
            case PRICE -> Comparator.comparingInt(ShippingTerminalMenu.CargoEntry::purchasePrice).reversed();
            case TYPE -> Comparator.comparing(ShippingTerminalMenu.CargoEntry::cargoType).thenComparing(ShippingTerminalMenu.CargoEntry::title);
            case LEVEL -> Comparator.comparingInt((ShippingTerminalMenu.CargoEntry entry) -> levelRank(entry.cargoLevel())).reversed();
        };
        this.entries.sort(comparator);
        this.selectedIndex = this.entries.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, this.entries.size() - 1);
        clampScroll();
        updateDeleteButton();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth, this.topPos + this.imageHeight, 0x99141414);
        drawPanelFrame(graphics, VEHICLE_X, VEHICLE_Y, VEHICLE_W, VEHICLE_H);
        drawPanelFrame(graphics, MODEL_X, MODEL_Y, MODEL_W, MODEL_H);
        drawPanelFrame(graphics, INFO_X, INFO_Y, INFO_W, INFO_H);
        drawPanelFrame(graphics, LIST_X, LIST_Y, LIST_W, LIST_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawLicense(graphics);
        drawShippingStatsRadar(graphics);
        drawCargoModel(graphics);
        drawCargoInfo(graphics);
        drawCargoList(graphics);
        drawTerminalFeedback(graphics);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Rect list = fillArea(LIST_X, LIST_Y, LIST_W, LIST_H);
        int relX = (int) mouseX - this.leftPos - list.x();
        int relY = (int) mouseY - this.topPos - list.y();
        if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
            int index = this.scrollOffset + relY / ROW_H;
            if (index >= 0 && index < this.entries.size()) {
                this.selectedIndex = index;
                updateDeleteButton();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Rect list = fillArea(LIST_X, LIST_Y, LIST_W, LIST_H);
        int relX = (int) mouseX - this.leftPos - list.x();
        int relY = (int) mouseY - this.topPos - list.y();
        if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
            setScrollOffset(this.scrollOffset - (int) Math.signum(scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void drawLicense(GuiGraphics graphics) {
        CargoShippingLicense.Progress progress = this.menu.getLicenseProgress();
        ResourceLocation icon = licenseIcon(progress.currentLevel());
        blit(graphics, icon, LICENSE_X_POS, LICENSE_Y_POS, LICENSE_SIZE, LICENSE_SIZE);
        int percent = (int) Math.round(progress.progressRatio() * 100.0D);
        graphics.drawString(this.font, trim(text("license.current_progress", percent), PROGRESS_W), PROGRESS_X, PROGRESS_Y - 13, 0xF0F0F0, false);
        graphics.fill(PROGRESS_X, PROGRESS_Y, PROGRESS_X + PROGRESS_W, PROGRESS_Y + PROGRESS_H, 0xFFB9CDEA);
        graphics.fill(PROGRESS_X, PROGRESS_Y, PROGRESS_X + (int) (PROGRESS_W * progress.progressRatio()), PROGRESS_Y + PROGRESS_H, 0xFF4E91F2);
        String next = progress.nextLevel().isBlank()
            ? text("license.max_level")
            : text("license.next_level", progress.nextLevel(), progress.remainingScore());
        graphics.drawString(this.font, trim(next, PROGRESS_W), PROGRESS_X, PROGRESS_Y + PROGRESS_H + 8, 0xF0F0F0, false);
    }

    private void drawShippingStatsRadar(GuiGraphics graphics) {
        PlayerShippingStatsSavedData.Snapshot stats = this.menu.getShippingStats();
        drawCentered(graphics, text("stats.shipping_count"), RADAR_CENTER_X, VEHICLE_Y + 38 + RADAR_OFFSET_Y, 0x9CD7FF);
        drawCentered(graphics, String.valueOf(stats.shippingCount()), RADAR_CENTER_X, VEHICLE_Y + 49 + RADAR_OFFSET_Y, 0xCDEBFF);
        drawCentered(graphics, text("stats.earned_amount"), VEHICLE_X + 61 + RADAR_OFFSET_X, VEHICLE_Y + 95 + RADAR_OFFSET_Y, 0xFFD36A);
        drawCentered(graphics, String.valueOf(stats.earnedAmount()), VEHICLE_X + 61 + RADAR_OFFSET_X, VEHICLE_Y + 106 + RADAR_OFFSET_Y, 0xFFE6A6);
        drawCentered(graphics, text("stats.total_weight"), VEHICLE_X + VEHICLE_W - 64 + RADAR_OFFSET_X, VEHICLE_Y + 95 + RADAR_OFFSET_Y, 0xB7E27E);
        drawCentered(graphics, CargoMassFormatter.format(stats.totalWeight()), VEHICLE_X + VEHICLE_W - 64 + RADAR_OFFSET_X, VEHICLE_Y + 106 + RADAR_OFFSET_Y, 0xD8F0B3);
        drawCentered(graphics, text("stats.average_integrity"), VEHICLE_X + 92 + RADAR_OFFSET_X, VEHICLE_Y + 176 + RADAR_OFFSET_Y, 0x85E6B8);
        drawCentered(graphics, Math.round(stats.averageIntegrityRatio() * 100.0D) + "%", VEHICLE_X + 92 + RADAR_OFFSET_X, VEHICLE_Y + 187 + RADAR_OFFSET_Y, 0xBDF4D9);
        drawCentered(graphics, text("stats.carrier_time"), VEHICLE_X + VEHICLE_W - 92 + RADAR_OFFSET_X, VEHICLE_Y + 176 + RADAR_OFFSET_Y, 0xD6B0FF);
        drawCentered(graphics, formatTravelTime(stats.carrierTicks()), VEHICLE_X + VEHICLE_W - 92 + RADAR_OFFSET_X, VEHICLE_Y + 187 + RADAR_OFFSET_Y, 0xE8D7FF);

        for (int ring = 1; ring <= 4; ring++) {
            drawRadarPolygon(graphics, RADAR_RADIUS * ring / 4, 0x665C462A);
        }
        for (int i = 0; i < 5; i++) {
            int[] point = radarPoint(i, RADAR_RADIUS);
            drawLine(graphics, RADAR_CENTER_X, RADAR_CENTER_Y, point[0], point[1], 0x885C462A);
        }
        drawRadarValues(graphics, radarValues(stats));
    }

    private void drawRadarPolygon(GuiGraphics graphics, int radius, int color) {
        int[] previous = radarPoint(4, radius);
        for (int i = 0; i < 5; i++) {
            int[] point = radarPoint(i, radius);
            drawLine(graphics, previous[0], previous[1], point[0], point[1], color);
            previous = point;
        }
    }

    private void drawRadarValues(GuiGraphics graphics, double[] values) {
        int[] previous = radarValuePoint(4, values);
        for (int i = 0; i < 5; i++) {
            int[] point = radarValuePoint(i, values);
            drawLine(graphics, previous[0], previous[1], point[0], point[1], 0xFFE6C66F);
            drawPoint(graphics, point[0], point[1], 0xFFFFE6A3);
            previous = point;
        }
    }

    private int[] radarValuePoint(int index, double[] values) {
        double value = index >= 0 && index < values.length ? values[index] : 0.0D;
        return radarPoint(index, (int) Math.round(RADAR_RADIUS * Mth.clamp(value, 0.0D, 1.0D)));
    }

    private double[] radarValues(PlayerShippingStatsSavedData.Snapshot stats) {
        if (stats == null || stats.shippingCount() <= 0) {
            return new double[] { 0.0D, 0.0D, 0.0D, 0.0D, 0.0D };
        }
        ShippingStatsConfig config = statsConfig();
        return new double[] {
            scaleGrowing(stats.shippingCount(), config.shippingCountK()),
            scaleGrowing(stats.totalWeight(), config.totalWeightK()),
            scaleGrowing(stats.carrierTicks(), config.carrierTimeKTicks()),
            Mth.clamp(stats.integrityScore(), 0.0D, 1.0D),
            scaleGrowing(stats.earnedAmount(), config.earnedAmountK())
        };
    }

    private ShippingStatsConfig statsConfig() {
        return this.menu.getShippingStatsConfig();
    }

    private double scaleGrowing(double value, double k) {
        double safeValue = Math.max(0.0D, value);
        double safeK = Math.max(1.0D, k);
        return safeValue / (safeValue + safeK);
    }

    private String formatTravelTime(long ticks) {
        if (ticks <= 0L) {
            return "00:00";
        }
        long totalSeconds = ticks / 20L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        if (minutes < 100L) {
            return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds);
        }
        long hours = minutes / 60L;
        long remainMinutes = minutes % 60L;
        return String.format(java.util.Locale.ROOT, "%dh%02d", hours, remainMinutes);
    }

    private int[] radarPoint(int index, int radius) {
        double angle = Math.toRadians(-90.0D + index * 72.0D);
        int x = RADAR_CENTER_X + (int) Math.round(Math.cos(angle) * radius);
        int y = RADAR_CENTER_Y + (int) Math.round(Math.sin(angle) * radius);
        return new int[] { x, y };
    }

    private void drawLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps <= 0) {
            drawPoint(graphics, x0, y0, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / steps;
            int y = y0 + (y1 - y0) * i / steps;
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private void drawPoint(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x - 1, y - 1, x + 2, y + 2, color);
    }

    private void drawCentered(GuiGraphics graphics, String value, int centerX, int y, int color) {
        graphics.drawString(this.font, value, centerX - this.font.width(value) / 2, y, color, false);
    }

    private void drawCargoModel(GuiGraphics graphics) {
        Rect model = contentArea(MODEL_X, MODEL_Y, MODEL_W, MODEL_H, MODEL_PAD_X, MODEL_PAD_Y);
        ShippingTerminalMenu.CargoEntry selected = selectedEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), model.x() + 8, model.y() + model.height() / 2 - 4, 0xD0D0D0, false);
            return;
        }
        CargoDefinition definition = cargoDefinitionFor(selected.cargoDefinitionId());
        CargoStructurePreview.draw(graphics, this.font, this.menu.getStructurePreview(selected.cargoDefinitionId()), model.x(), model.y(), model.width(), model.height(), 0xD0D0D0, text("label.preview_unavailable"));
    }

    private void drawCargoInfo(GuiGraphics graphics) {
        Rect infoArea = contentArea(INFO_X, INFO_Y, INFO_W, INFO_H, INFO_PAD_X, INFO_PAD_Y);
        int y = infoArea.y();
        ShippingTerminalMenu.CargoEntry selected = selectedEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), infoArea.x(), y, 0xD0D0D0, false);
            return;
        }
        CargoDisplayInfo info = displayInfo(selected);
        List<String> lines = new ArrayList<>();
        lines.add(text("info.name", info.title()));
        lines.add(text("info.definition", info.cargoDefinitionId()));
        lines.add(text("info.level", info.cargoLevel()));
        lines.add(text("info.cargo_units", info.cargoUnits()));
        lines.add(text("info.type", cargoTypeName(info.cargoType())));
        lines.add(text("info.weight", CargoMassFormatter.format(info.mass())));
        if (info.hasIntegrity()) {
            lines.add(text("info.integrity", Math.round(info.integrityRatio() * 100.0D)));
        }
        lines.add(text("info.purchase_price", purchaseText(info)));
        lines.add(text("info.license_experience", info.expectedLicenseExperience()));
        for (String line : lines) {
            graphics.drawString(this.font, trim(line, infoArea.width()), infoArea.x(), y, 0xE8E8E8, false);
            y += 11;
            if (y > infoArea.y() + infoArea.height() - 9) {
                break;
            }
        }
    }

    private void drawCargoList(GuiGraphics graphics) {
        Rect list = fillArea(LIST_X, LIST_Y, LIST_W, LIST_H);
        int textPad = 6;
        int startY = list.y();
        int rows = Math.max(1, list.height() / ROW_H);
        for (int i = 0; i < rows; i++) {
            int index = this.scrollOffset + i;
            int x = list.x();
            int y = startY + i * ROW_H;
            boolean selected = index == this.selectedIndex;
            if (selected) {
                graphics.fill(list.x(), y - 1, list.x() + list.width(), y + ROW_H - 2, 0x884E91F2);
            }
            if (index >= this.entries.size()) {
                continue;
            }
            ShippingTerminalMenu.CargoEntry entry = this.entries.get(index);
            CargoDisplayInfo info = displayInfo(entry);
            int color = selected ? 0xFFFFFF : 0xE8E8E8;
            graphics.drawString(this.font, trim(info.title(), list.width() - textPad * 2), x + textPad, y + 2, color, false);
            graphics.drawString(this.font, trim(text("list.level_price", info.cargoLevel(), listPurchaseText(info)), list.width() - textPad * 2), x + textPad, y + 14, selected ? 0xE6D38B : 0xC7B071, false);
            graphics.drawString(this.font, trim(statusText(info), list.width() - textPad * 2), x + textPad, y + 26, statusColor(info), false);
        }
    }

    private ShippingTerminalMenu.CargoEntry selectedEntry() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.entries.size()) {
            return null;
        }
        return this.entries.get(this.selectedIndex);
    }

    private void deleteSelectedCargo() {
        ShippingTerminalMenu.CargoEntry selected = selectedEntry();
        if (selected == null) {
            updateDeleteButton();
            return;
        }
        this.pendingDeleteCargoBoxId = selected.cargoBoxId();
        setFeedback(text("feedback.delete_processing"), true);
        PacketDistributor.sendToServer(new TriggerShippingTerminalDeletePacket(this.menu.getBlockPos(), selected.cargoBoxId()));
    }

    public void setFeedback(String message, boolean success) {
        this.feedbackMessage = message == null ? "" : message.trim();
        this.feedbackSuccess = success;
        if (success && this.pendingDeleteCargoBoxId > 0L) {
            removeEntryByCargoBoxId(this.pendingDeleteCargoBoxId);
            this.pendingDeleteCargoBoxId = -1L;
        } else if (!success) {
            this.pendingDeleteCargoBoxId = -1L;
        }
        updateDeleteButton();
    }

    private void removeEntryByCargoBoxId(long cargoBoxId) {
        int index = -1;
        for (int i = 0; i < this.entries.size(); i++) {
            if (this.entries.get(i).cargoBoxId() == cargoBoxId) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return;
        }
        this.entries.remove(index);
        this.selectedIndex = this.entries.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, this.entries.size() - 1);
        clampScroll();
    }

    private void drawTerminalFeedback(GuiGraphics graphics) {
        if (this.feedbackMessage.isBlank()) {
            return;
        }
        int x = INFO_X + 4;
        int y = 323;
        int width = INFO_W - 8;
        int color = this.feedbackSuccess ? 0x8ED081 : 0xFF8A8A;
        int lineCount = 0;
        for (FormattedCharSequence line : this.font.split(Component.literal(this.feedbackMessage), width)) {
            graphics.drawString(this.font, line, x, y, color, false);
            y += 12;
            lineCount++;
            if (lineCount >= 1) {
                break;
            }
        }
    }

    private static Rect contentArea(int x, int y, int width, int height, int padX, int padY) {
        Rect fill = fillArea(x, y, width, height);
        int contentX = fill.x() + padX;
        int contentY = fill.y() + padY;
        int contentW = Math.max(0, fill.width() - padX * 2);
        int contentH = Math.max(0, fill.height() - padY * 2);
        return new Rect(contentX, contentY, contentW, contentH);
    }

    private static Rect fillArea(int x, int y, int width, int height) {
        int border = UiSkin.CAROVERSE_PANEL_BORDER;
        int contentX = x + border;
        int contentY = y + border;
        int contentW = Math.max(0, width - border * 2);
        int contentH = Math.max(0, height - border * 2);
        return new Rect(contentX, contentY, contentW, contentH);
    }

    private record Rect(int x, int y, int width, int height) {
    }

    private void updateDeleteButton() {
        if (this.deleteButton == null) {
            return;
        }
        ShippingTerminalMenu.CargoEntry selected = selectedEntry();
        this.deleteButton.active = selected != null;
        this.deleteButton.setMessage(tr(selected != null && "invalid".equalsIgnoreCase(selected.status())
            ? "button.delete_cargo_no_refund"
            : "button.delete_cargo"));
    }

    private CargoDefinition cargoDefinitionFor(String id) {
        return CargoDefinitionReloadListener.INSTANCE.get(id);
    }

    private CargoDisplayInfo displayInfo(ShippingTerminalMenu.CargoEntry entry) {
        if (entry == null) {
            return CargoDisplayInfo.empty();
        }
        return CargoDisplayInfo.fromSnapshot(
            entry.cargoBoxId(),
            entry.cargoDefinitionId(),
            entry.title(),
            entry.cargoType(),
            entry.cargoLevel(),
            entry.status(),
            entry.integrity(),
            entry.maxIntegrity(),
            entry.integrityRatio(),
            entry.purchaseCurrencyId(),
            entry.purchasePrice(),
            entry.licenseExperience(),
            entry.spawnGameTime(),
            this.menu.getStructurePreview(entry.cargoDefinitionId())
        );
    }

    private String purchaseText(CargoDisplayInfo info) {
        if (info.purchasePrice() <= 0) {
            return text("value.free");
        }
        return info.purchaseCurrencyId().isBlank() ? String.valueOf(info.purchasePrice()) : info.purchaseCurrencyId() + " x" + info.purchasePrice();
    }

    private String listPurchaseText(CargoDisplayInfo info) {
        if (info.purchasePrice() <= 0) {
            return text("value.free");
        }
        String currencyName = CargoDisplayInfo.currencyName(info.purchaseCurrencyId());
        return currencyName.isBlank() ? String.valueOf(info.purchasePrice()) : currencyName + " x" + info.purchasePrice();
    }

    private String statusText(CargoDisplayInfo info) {
        return "invalid".equalsIgnoreCase(info.status()) ? text("status.invalid") : text("status.active");
    }

    private int statusColor(CargoDisplayInfo info) {
        return "invalid".equalsIgnoreCase(info.status()) ? 0xFF7A7A : 0x8ED081;
    }

    private void clampScroll() {
        int rows = Math.max(1, fillArea(LIST_X, LIST_Y, LIST_W, LIST_H).height() / ROW_H);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, this.entries.size() - rows));
    }

    private void setScrollOffset(int offset) {
        this.scrollOffset = offset;
        clampScroll();
    }

    private String trim(String text, int width) {
        return this.font.width(text) <= width ? text : this.font.plainSubstrByWidth(text, width);
    }

    private void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, width, height);
    }

    private void drawPanelFrame(GuiGraphics graphics, int x, int y, int width, int height) {
        UiSkin.drawCaroversePanel(graphics, this.leftPos + x, this.topPos + y, width, height);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/shipping_terminal/" + name + ".png");
    }

    private static ResourceLocation licenseIcon(String level) {
        return switch (level == null ? "" : level) {
            case "M" -> LICENSE_M;
            case "L" -> LICENSE_L;
            case "X" -> LICENSE_X;
            case "XL" -> LICENSE_XL;
            default -> LICENSE_S;
        };
    }

    private static int levelRank(String cargoLevel) {
        return switch (cargoLevel == null ? "" : cargoLevel) {
            case "SP" -> 5;
            case "XL" -> 4;
            case "X" -> 3;
            case "L" -> 2;
            case "M" -> 1;
            default -> 0;
        };
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

    private static String cargoTypeName(String cargoType) {
        String safeCargoType = cargoType == null ? "" : cargoType.trim();
        return safeCargoType.isBlank() ? "-" : Component.translatable(CargoType.translationKey(safeCargoType)).getString();
    }

    private enum SortMode {
        STATUS,
        PRICE,
        TYPE,
        LEVEL
    }
}
