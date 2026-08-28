package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
import cn.or15.cargoverse.network.TriggerCargoHandlingUnloadPacket;
import cn.or15.cargoverse.network.UpdateShipIdentifierConfigPacket;
import cn.or15.cargoverse.trade.CargoTransactionQuantity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class CargoHandlingTerminalScreen extends AbstractContainerScreen<CargoHandlingTerminalMenu> {
    private static final String LANG = "screen.cargoverse.cargo_handling_terminal.";
    private static final int WIDTH = CargoTransferScreenSupport.WIDTH;
    private static final int HEIGHT = CargoTransferScreenSupport.HEIGHT;
    private int selectedContainerIndex = -1;
    private String selectedCargoGood = "";
    private int stockScroll;
    private int containerScroll;
    private long pendingShipId = -1L;
    private int pendingUnits;
    private String feedback = "";
    private boolean feedbackSuccess;
    private boolean configMode;
    private Component hoveredTooltip;
    private Button unloadButton;
    private Button configButton;
    private Button saveConfigButton;
    private Button previewButton;
    private EditBox quantityBox;
    private EditBox tradePointIdBox;
    private EditBox offsetXBox, offsetYBox, offsetZBox;
    private EditBox widthXBox, widthYBox, widthZBox;
    private final ShipIdentifierRangePreviewController rangePreview;

    public CargoHandlingTerminalScreen(CargoHandlingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = HEIGHT + 20;
        rangePreview = new ShipIdentifierRangePreviewController(menu.getBlockPos());
    }

    @Override protected void init() {
        super.init();
        unloadButton = addRenderableWidget(Button.builder(tr("button.unload"), button -> unloadSelected())
            .pos(leftPos + CargoTransferScreenSupport.CENTER_X + 8,
                topPos + CargoTransferScreenSupport.TRANSACTION_CONTROL_Y).size(86, 18).build());
        quantityBox = new EditBox(font, leftPos + CargoTransferScreenSupport.CENTER_X + 99,
            topPos + CargoTransferScreenSupport.TRANSACTION_CONTROL_Y, 76, 18, tr("label.trade_quantity"));
        quantityBox.setMaxLength(9);
        quantityBox.setFilter(value -> value.isEmpty() || value.matches("\\d{0,9}"));
        quantityBox.setHint(tr("label.trade_quantity"));
        addRenderableWidget(quantityBox);
        configButton = addRenderableWidget(Button.builder(tr("button.config"), button -> toggleConfig())
            .pos(leftPos + WIDTH - 57, topPos + 2).size(52, 14).build());
        configButton.visible = menu.isAdminMode();
        tradePointIdBox = field(leftPos + 160, topPos + 58, 180, menu.getTradePointId(), 64, false);
        offsetXBox = numericField(leftPos + 160, topPos + 94, menu.getScanOffsetX(), true);
        offsetYBox = numericField(leftPos + 220, topPos + 94, menu.getScanOffsetY(), true);
        offsetZBox = numericField(leftPos + 280, topPos + 94, menu.getScanOffsetZ(), true);
        widthXBox = numericField(leftPos + 160, topPos + 132, menu.getWidthX(), false);
        widthYBox = numericField(leftPos + 220, topPos + 132, menu.getWidthY(), false);
        widthZBox = numericField(leftPos + 280, topPos + 132, menu.getWidthZ(), false);
        saveConfigButton = addRenderableWidget(Button.builder(tr("button.save_config"), button -> saveConfig())
            .pos(leftPos + 160, topPos + 170).size(84, 18).build());
        previewButton = addRenderableWidget(Button.builder(tr("button.preview"), button -> toggleRangePreview())
            .pos(leftPos + 254, topPos + 170).size(84, 18).build());
        setConfigVisibility(false);
        updateButton();
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, 0xF0121212);
        panel(graphics, CargoTransferScreenSupport.LEFT_X, CargoTransferScreenSupport.TOP_Y,
            CargoTransferScreenSupport.LEFT_W, CargoTransferScreenSupport.STOCK_H);
        panel(graphics, CargoTransferScreenSupport.LEFT_X, CargoTransferScreenSupport.DETAIL_Y,
            CargoTransferScreenSupport.LEFT_W, CargoTransferScreenSupport.DETAIL_H);
        panel(graphics, CargoTransferScreenSupport.RIGHT_X, CargoTransferScreenSupport.TOP_Y,
            CargoTransferScreenSupport.RIGHT_W, CargoTransferScreenSupport.RIGHT_H);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        hoveredTooltip = null;
        graphics.drawString(font, title, 7, 6, 0xFFF2E5D0, false);
        if (configMode) {
            renderConfig(graphics);
            return;
        }
        int localMouseX = mouseX - leftPos;
        int localMouseY = mouseY - topPos;
        renderStocks(graphics, localMouseX, localMouseY);
        renderGoodDetails(graphics, localMouseX, localMouseY);
        renderContainerPreview(graphics);
        renderTransaction(graphics);
        renderContainers(graphics, localMouseX, localMouseY);
    }

    private void renderStocks(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = CargoTransferScreenSupport.LEFT_X + 10;
        int y = CargoTransferScreenSupport.STOCK_LIST_Y;
        List<CargoHandlingTerminalMenu.SupplyEntry> entries = menu.getSupplies();
        stockScroll = clampScroll(stockScroll, entries.size(), CargoTransferScreenSupport.STOCK_ROWS_VISIBLE);
        CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
        for (int i = stockScroll; i < Math.min(entries.size(), stockScroll + CargoTransferScreenSupport.STOCK_ROWS_VISIBLE); i++) {
            CargoHandlingTerminalMenu.SupplyEntry entry = entries.get(i);
            boolean matches = container != null && entry.cargoGood().equals(container.cargoGood());
            boolean enabled = entry.unlocked() && matches && entry.current() < entry.maximum();
            CargoTransferScreenSupport.renderStockRow(graphics, font, entry.cargoGood(), entry.current(),
                entry.maximum(), x, y, entry.cargoGood().equals(selectedCargoGood), enabled);
            if (inside(mouseX, mouseY, x, y, 16, 16))
                hoveredTooltip = CargoTransferScreenSupport.cargoName(entry.cargoGood());
            y += CargoTransferScreenSupport.STOCK_ROW_H;
        }
        CargoTransferScreenSupport.renderScrollBar(graphics,
            CargoTransferScreenSupport.LEFT_X + 3,
            CargoTransferScreenSupport.TOP_Y + 3,
            CargoTransferScreenSupport.STOCK_H - 6,
            entries.size(), CargoTransferScreenSupport.STOCK_ROWS_VISIBLE, stockScroll);
        if (entries.isEmpty()) graphics.drawString(font, tr("empty.no_demand"), x, y, 0xFF9A9187, false);
    }

    private void renderGoodDetails(GuiGraphics graphics, int mouseX, int mouseY) {
        CargoHandlingTerminalMenu.SupplyEntry supply = selectedSupply();
        CargoTransferScreenSupport.MaterialView view = supply == null ? null : new CargoTransferScreenSupport.MaterialView(
            supply.cargoGood(), supply.baseUnitPrice(), supply.currencyName(), supply.marketModifier(),
            supply.unitMass(), supply.affixIdsRaw());
        Component affix = CargoTransferScreenSupport.renderGoodDetails(graphics, font, view,
            CargoTransferScreenSupport.LEFT_X + 8, CargoTransferScreenSupport.DETAIL_Y + 10, mouseX, mouseY);
        if (affix != null) hoveredTooltip = affix;
    }

    private void renderContainerPreview(GuiGraphics graphics) {
        CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
        if (container == null) {
            graphics.drawCenteredString(font, tr("empty.select_container"),
                CargoTransferScreenSupport.CENTER_X + CargoTransferScreenSupport.CENTER_W / 2, 66, 0xFF9A9187);
            return;
        }
        CargoStructurePreview.draw(graphics, font, menu.getPreview(container.shipId()),
            CargoTransferScreenSupport.PREVIEW_X, CargoTransferScreenSupport.PREVIEW_MODEL_Y,
            CargoTransferScreenSupport.PREVIEW_W, CargoTransferScreenSupport.PREVIEW_H,
            0xFFD0D0D0, tr("label.preview_unavailable").getString(), 1.2F,
            CargoTransferScreenSupport.PREVIEW_X, CargoTransferScreenSupport.PREVIEW_Y,
            CargoTransferScreenSupport.PREVIEW_W, CargoTransferScreenSupport.PREVIEW_SCISSOR_H);
    }

    private void renderTransaction(GuiGraphics graphics) {
        CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoHandlingTerminalMenu.SupplyEntry supply = selectedSupply();
        int x = CargoTransferScreenSupport.CENTER_X + 12;
        if (container == null) return;
        int requested = CargoTransferScreenSupport.parseQuantity(quantityBox.getValue());
        int units = effectiveUnits(container, supply);
        double massDelta = (supply == null ? container.unitMass() : supply.unitMass()) * units;
        int nextAmount = Math.max(0, container.amount() - units);
        graphics.drawString(font, tr("info.capacity", container.amount(), container.capacity()), x, 122, 0xFFF2E5D0, false);
        graphics.drawString(font, tr("preview.remove_units", units), x + 112, 122, 0xFF55DD66, false);
        graphics.drawString(font, tr("info.mass", CargoTransferScreenSupport.formatDecimal(container.totalMass())), x, 135, 0xFFF2E5D0, false);
        graphics.drawString(font, tr("preview.remove_mass", CargoTransferScreenSupport.formatDecimal(massDelta)),
            x + 112, 135, 0xFF55DD66, false);
        graphics.drawString(font, tr("info.integrity", Math.round(container.integrityRatio() * 100.0D)), x, 148, 0xFFF2E5D0, false);
        graphics.drawString(font, tr(nextAmount <= 0 && units > 0 ? "preview.empty_after" : "preview.integrity_unchanged"),
            x + 112, 148, 0xFF55DD66, false);
        graphics.drawString(font, tr("info.durability", format(container.durability()), format(container.maxDurability())), x, 161, 0xFFF2E5D0, false);
        int total = supply == null ? 0 : supply.totalPrice(units, container.integrityRatio());
        String status = feedback.isBlank() && requested > 0 ? transactionReason(container, supply, units) : feedback;
        if (status.isBlank()) {
            graphics.drawString(font, tr("info.total_price", total), x,
                CargoTransferScreenSupport.TRANSACTION_STATUS_Y, 0xFFFFC36A, false);
        } else {
            graphics.drawString(font, shortText(status, 174), x,
                CargoTransferScreenSupport.TRANSACTION_STATUS_Y,
                !feedback.isBlank() && feedbackSuccess ? 0xFF55DD66 : 0xFFFFB06A, false);
        }
    }

    private void renderContainers(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = CargoTransferScreenSupport.RIGHT_X + 11;
        int y = CargoTransferScreenSupport.CONTAINER_LIST_Y;
        List<CargoHandlingTerminalMenu.ContainerEntry> entries = menu.getContainers();
        containerScroll = clampScroll(containerScroll, entries.size(), CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE);
        for (int i = containerScroll; i < Math.min(entries.size(),
            containerScroll + CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE); i++) {
            CargoHandlingTerminalMenu.ContainerEntry entry = entries.get(i);
            if (i == selectedContainerIndex) graphics.fill(x - 2, y - 3,
                CargoTransferScreenSupport.RIGHT_X + CargoTransferScreenSupport.RIGHT_W - 3,
                y + 24, 0xCC315D91);
            int color = entry.eligible() ? 0xFFF1E3CF : 0xFF958B80;
            graphics.drawString(font, shortText(entry.title(), 68), x, y, color, false);
            graphics.drawString(font, shortText(tr("list.durability", format(entry.durability()),
                format(entry.maxDurability())).getString(), 68), x, y + 11, color, false);
            int iconX = x + 71;
            TradePointCargoIconRenderer.render(graphics, entry.cargoGood(), iconX, y + 1, 16);
            if (inside(mouseX, mouseY, iconX, y + 1, 16, 16))
                hoveredTooltip = CargoTransferScreenSupport.cargoName(entry.cargoGood());
            y += CargoTransferScreenSupport.CONTAINER_ROW_H;
        }
        CargoTransferScreenSupport.renderScrollBar(graphics,
            CargoTransferScreenSupport.RIGHT_X + 3,
            CargoTransferScreenSupport.TOP_Y + 3,
            CargoTransferScreenSupport.RIGHT_H - 6,
            entries.size(), CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE, containerScroll);
        if (entries.isEmpty()) graphics.drawString(font, tr("empty.scan"), x, y, 0xFF9A9187, false);
    }

    private void unloadSelected() {
        CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoHandlingTerminalMenu.SupplyEntry supply = selectedSupply();
        int requested = CargoTransferScreenSupport.parseQuantity(quantityBox.getValue());
        int units = effectiveUnits(container, supply);
        if (container == null || supply == null || pendingShipId > 0L || units <= 0) return;
        pendingShipId = container.shipId();
        pendingUnits = units;
        feedback = tr("feedback.processing").getString();
        feedbackSuccess = false;
        updateButton();
        PacketDistributor.sendToServer(new TriggerCargoHandlingUnloadPacket(menu.getBlockPos(), container.shipId(), requested));
    }

    public void setFeedback(String message, boolean success, int transferredUnits) {
        feedback = message == null ? "" : message;
        feedbackSuccess = success;
        int appliedUnits = transferredUnits > 0 ? transferredUnits : pendingUnits;
        if (success && pendingShipId > 0L) menu.applySuccessfulUnload(pendingShipId, appliedUnits);
        pendingShipId = -1L;
        pendingUnits = 0;
        updateButton();
    }

    private void updateButton() {
        if (unloadButton == null || quantityBox == null) return;
        CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoHandlingTerminalMenu.SupplyEntry supply = selectedSupply();
        unloadButton.active = !configMode && pendingShipId <= 0L && container != null && container.eligible()
            && supply != null && supply.unlocked() && supply.cargoGood().equals(container.cargoGood())
            && effectiveUnits(container, supply) > 0;
    }

    private int effectiveUnits(CargoHandlingTerminalMenu.ContainerEntry container,
                               CargoHandlingTerminalMenu.SupplyEntry supply) {
        if (container == null || supply == null || !supply.cargoGood().equals(container.cargoGood())) return 0;
        return CargoTransactionQuantity.unloading(CargoTransferScreenSupport.parseQuantity(quantityBox.getValue()),
            container.amount(), Math.max(0.0D, supply.maximum() - supply.current()));
    }

    private String transactionReason(CargoHandlingTerminalMenu.ContainerEntry container,
                                     CargoHandlingTerminalMenu.SupplyEntry supply, int units) {
        if (!container.eligible()) return reason(container.reason());
        if (supply == null || !supply.cargoGood().equals(container.cargoGood()))
            return tr("reason.select_matching_inventory").getString();
        if (!supply.unlocked()) return tr("reason.not_accepted").getString();
        if (supply.current() >= supply.maximum()) return tr("reason.insufficient_capacity").getString();
        if (units <= 0) return tr("reason.invalid_quantity").getString();
        return "";
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        updateButton();
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hoveredTooltip != null && !configMode) graphics.renderTooltip(font, hoveredTooltip, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (configMode) return super.mouseClicked(mouseX, mouseY, button);
        int x = (int) mouseX - leftPos;
        int y = (int) mouseY - topPos;
        int stockY = CargoTransferScreenSupport.STOCK_LIST_Y - 3;
        if (x >= CargoTransferScreenSupport.LEFT_X && x < CargoTransferScreenSupport.LEFT_X + CargoTransferScreenSupport.LEFT_W
            && y >= stockY && y < stockY + CargoTransferScreenSupport.STOCK_ROWS_VISIBLE * CargoTransferScreenSupport.STOCK_ROW_H) {
            List<CargoHandlingTerminalMenu.SupplyEntry> values = menu.getSupplies();
            int index = stockScroll + (y - stockY) / CargoTransferScreenSupport.STOCK_ROW_H;
            if (index >= 0 && index < values.size()) {
                CargoHandlingTerminalMenu.SupplyEntry supply = values.get(index);
                CargoHandlingTerminalMenu.ContainerEntry container = selectedContainer();
                if (container != null && supply.unlocked() && supply.cargoGood().equals(container.cargoGood())
                    && supply.current() < supply.maximum()) {
                    selectedCargoGood = supply.cargoGood();
                    feedback = "";
                    updateButton();
                    return true;
                }
            }
        }
        int listY = CargoTransferScreenSupport.CONTAINER_LIST_Y - 3;
        if (x >= CargoTransferScreenSupport.RIGHT_X && x < WIDTH && y >= listY) {
            int index = containerScroll + (y - listY) / CargoTransferScreenSupport.CONTAINER_ROW_H;
            if (index >= 0 && index < menu.getContainers().size()) {
                selectedContainerIndex = index;
                CargoHandlingTerminalMenu.ContainerEntry container = menu.getContainers().get(index);
                selectedCargoGood = container.cargoGood();
                feedback = "";
                updateButton();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (configMode) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int x = (int) mouseX - leftPos;
        if (x >= CargoTransferScreenSupport.RIGHT_X) {
            containerScroll = clampScroll(containerScroll - (int) Math.signum(scrollY),
                menu.getContainers().size(), CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE);
            return true;
        }
        if (x < CargoTransferScreenSupport.LEFT_X + CargoTransferScreenSupport.LEFT_W) {
            stockScroll = clampScroll(stockScroll - (int) Math.signum(scrollY), menu.getSupplies().size(),
                CargoTransferScreenSupport.STOCK_ROWS_VISIBLE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private CargoHandlingTerminalMenu.ContainerEntry selectedContainer() {
        List<CargoHandlingTerminalMenu.ContainerEntry> values = menu.getContainers();
        return selectedContainerIndex >= 0 && selectedContainerIndex < values.size() ? values.get(selectedContainerIndex) : null;
    }

    private CargoHandlingTerminalMenu.SupplyEntry selectedSupply() {
        if (selectedCargoGood.isBlank()) return null;
        return menu.getSupplies().stream().filter(value -> value.cargoGood().equals(selectedCargoGood))
            .findFirst().orElse(null);
    }

    private EditBox field(int x, int y, int width, String value, int maxLength, boolean signed) {
        EditBox box = new EditBox(font, x, y, width, 16, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        if (maxLength <= 4) box.setFilter(text -> text.isEmpty() || text.matches(signed ? "-?\\d{0,3}" : "\\d{0,2}"));
        return addRenderableWidget(box);
    }

    private EditBox numericField(int x, int y, int value, boolean signed) {
        return field(x, y, 42, String.valueOf(value), signed ? 4 : 2, signed);
    }

    private void toggleConfig() {
        configMode = !configMode;
        configButton.setMessage(tr(configMode ? "button.back" : "button.config"));
        setConfigVisibility(configMode);
    }

    private void setConfigVisibility(boolean visible) {
        for (EditBox box : List.of(tradePointIdBox, offsetXBox, offsetYBox, offsetZBox, widthXBox, widthYBox, widthZBox))
            box.visible = visible;
        saveConfigButton.visible = visible;
        previewButton.visible = visible;
        unloadButton.visible = !visible;
        quantityBox.visible = !visible;
    }

    private void saveConfig() {
        int ox = parse(offsetXBox, menu.getScanOffsetX(), -64, 64);
        int oy = parse(offsetYBox, menu.getScanOffsetY(), -64, 64);
        int oz = parse(offsetZBox, menu.getScanOffsetZ(), -64, 64);
        int wx = parse(widthXBox, menu.getWidthX(), 1, 64);
        int wy = parse(widthYBox, menu.getWidthY(), 1, 64);
        int wz = parse(widthZBox, menu.getWidthZ(), 1, 64);
        PacketDistributor.sendToServer(new UpdateShipIdentifierConfigPacket(menu.getBlockPos(),
            tradePointIdBox.getValue().trim(), ox, oy, oz, wx, wy, wz));
        rangePreview.update(minecraft, ox, oy, oz, wx, wy, wz);
        feedback = tr("feedback.config_saved").getString();
        feedbackSuccess = true;
    }

    private void toggleRangePreview() {
        if (minecraft == null || minecraft.level == null) return;
        var blockEntity = minecraft.level.getBlockEntity(menu.getBlockPos());
        if (blockEntity instanceof cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity sensor) {
            rangePreview.toggle(minecraft, sensor, offsetXBox, offsetYBox, offsetZBox, widthXBox, widthYBox, widthZBox);
            previewButton.setMessage(rangePreview.buttonLabel(minecraft));
        }
    }

    private void renderConfig(GuiGraphics graphics) {
        graphics.drawCenteredString(font, tr("config.title"), WIDTH / 2, 34, 0xFFFFD9A0);
        graphics.drawString(font, tr("config.trade_point"), 160, 47, 0xFFD8C9B4, false);
        graphics.drawString(font, tr("config.offset"), 160, 83, 0xFFD8C9B4, false);
        graphics.drawString(font, "X", 147, 98, 0xFFD8C9B4, false);
        graphics.drawString(font, "Y", 207, 98, 0xFFD8C9B4, false);
        graphics.drawString(font, "Z", 267, 98, 0xFFD8C9B4, false);
        graphics.drawString(font, tr("config.size"), 160, 121, 0xFFD8C9B4, false);
        graphics.drawString(font, "X", 147, 136, 0xFFD8C9B4, false);
        graphics.drawString(font, "Y", 207, 136, 0xFFD8C9B4, false);
        graphics.drawString(font, "Z", 267, 136, 0xFFD8C9B4, false);
        graphics.drawString(font, tr("config.range_note"), 160, 201, 0xFF9A9187, false);
        if (!feedback.isBlank()) graphics.drawString(font, shortText(feedback, 280), 160, 216,
            feedbackSuccess ? 0xFF55DD66 : 0xFFFFB06A, false);
    }

    private static int parse(EditBox box, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(box.getValue()))); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private String reason(String key) {
        return key == null || key.isBlank() ? "" : Component.translatable(key).getString();
    }

    private String shortText(String value, int width) { return font.plainSubstrByWidth(value == null ? "" : value, width); }
    private static String format(double value) { return Long.toString(Math.round(Math.max(0.0D, value))); }
    private static int clampScroll(int value, int size, int visible) { return Math.max(0, Math.min(value, Math.max(0, size - visible))); }
    private static boolean inside(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        UiSkin.drawCargoVersePanel(graphics, leftPos + x, topPos + y, width, height);
    }
    private static Component tr(String key, Object... args) { return Component.translatable(LANG + key, args); }
}
