package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.menu.CargoLoadingTerminalMenu;
import cn.or15.cargoverse.network.TriggerCargoLoadingPacket;
import cn.or15.cargoverse.network.UpdateShipIdentifierConfigPacket;
import cn.or15.cargoverse.trade.CargoLoadingRules;
import cn.or15.cargoverse.trade.CargoTransactionQuantity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class CargoLoadingTerminalScreen extends AbstractContainerScreen<CargoLoadingTerminalMenu> {
    private static final String LANG = "screen.cargoverse.cargo_loading_terminal.";
    private static final int WIDTH = CargoTransferScreenSupport.WIDTH;
    private static final int HEIGHT = CargoTransferScreenSupport.HEIGHT;
    private int selectedContainerIndex = -1;
    private String selectedCargoGood = "";
    private int stockScroll;
    private int containerScroll;
    private long pendingShipId = -1L;
    private String pendingCargoGood = "";
    private int pendingUnits;
    private String feedback = "";
    private boolean feedbackSuccess;
    private boolean configMode;
    private Component hoveredTooltip;
    private Button loadButton;
    private Button configButton;
    private Button saveConfigButton;
    private Button previewButton;
    private EditBox quantityBox;
    private EditBox tradePointIdBox;
    private EditBox offsetXBox, offsetYBox, offsetZBox;
    private EditBox widthXBox, widthYBox, widthZBox;
    private final ShipIdentifierRangePreviewController rangePreview;

    public CargoLoadingTerminalScreen(CargoLoadingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = HEIGHT + 20;
        rangePreview = new ShipIdentifierRangePreviewController(menu.getBlockPos());
    }

    @Override protected void init() {
        super.init();
        loadButton = addRenderableWidget(Button.builder(tr("button.load"), button -> loadSelected())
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
        List<CargoLoadingTerminalMenu.LoadOption> entries = menu.getGoodOptions();
        stockScroll = clampScroll(stockScroll, entries.size(), CargoTransferScreenSupport.STOCK_ROWS_VISIBLE);
        for (int i = stockScroll; i < Math.min(entries.size(), stockScroll + CargoTransferScreenSupport.STOCK_ROWS_VISIBLE); i++) {
            CargoLoadingTerminalMenu.LoadOption entry = entries.get(i);
            CargoLoadingTerminalMenu.LoadOption current = optionFor(entry.cargoGood());
            CargoTransferScreenSupport.renderStockRow(graphics, font, entry.cargoGood(), entry.availableStock(),
                entry.maximumStock(), x, y, entry.cargoGood().equals(selectedCargoGood),
                current != null && current.selectable());
            if (inside(mouseX, mouseY, x, y, 16, 16)) hoveredTooltip = CargoTransferScreenSupport.cargoName(entry.cargoGood());
            y += CargoTransferScreenSupport.STOCK_ROW_H;
        }
        CargoTransferScreenSupport.renderScrollBar(graphics,
            CargoTransferScreenSupport.LEFT_X + 3,
            CargoTransferScreenSupport.TOP_Y + 3,
            CargoTransferScreenSupport.STOCK_H - 6,
            entries.size(), CargoTransferScreenSupport.STOCK_ROWS_VISIBLE, stockScroll);
        if (entries.isEmpty()) graphics.drawString(font, tr("empty.no_material"), x, y, 0xFF9A9187, false);
    }

    private void renderGoodDetails(GuiGraphics graphics, int mouseX, int mouseY) {
        CargoLoadingTerminalMenu.LoadOption option = selectedMaterial();
        CargoTransferScreenSupport.MaterialView view = option == null ? null : new CargoTransferScreenSupport.MaterialView(
            option.cargoGood(), option.baseUnitPrice(), option.currencyName(), option.marketModifier(),
            option.unitMass(), option.affixIdsRaw());
        Component affix = CargoTransferScreenSupport.renderGoodDetails(graphics, font, view,
            CargoTransferScreenSupport.LEFT_X + 8, CargoTransferScreenSupport.DETAIL_Y + 10, mouseX, mouseY);
        if (affix != null) hoveredTooltip = affix;
    }

    private void renderContainerPreview(GuiGraphics graphics) {
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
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
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoLoadingTerminalMenu.LoadOption option = selectedOption();
        int x = CargoTransferScreenSupport.CENTER_X + 12;
        if (container == null) return;
        int requested = CargoTransferScreenSupport.parseQuantity(quantityBox.getValue());
        int remaining = Math.max(0, container.capacity() - container.amount());
        CargoTransactionQuantity.Loading quantity = option == null
            ? new CargoTransactionQuantity.Loading(0, false)
            : CargoTransactionQuantity.loading(requested, option.availableStock(), remaining);
        int units = quantity.effectiveUnits();
        double massDelta = option == null ? 0.0D : option.unitMass() * units;
        double nextIntegrity = option == null ? container.integrityRatio()
            : CargoLoadingRules.blendedIntegrityRatio(container.amount(), container.integrityRatio(), units);
        int deltaIntegrity = (int) Math.round((nextIntegrity - container.integrityRatio()) * 100.0D);
        graphics.drawString(font, tr("info.capacity", container.amount(), container.capacity()), x, 122, 0xFFF2E5D0, false);
        graphics.drawString(font, quantity.overloaded() ? tr("preview.overload") : tr("preview.add_units", units),
            x + 112, 122, quantity.overloaded() ? 0xFFFF5555 : 0xFFFF7777, false);
        graphics.drawString(font, tr("info.mass", CargoTransferScreenSupport.formatDecimal(container.totalMass())), x, 135, 0xFFF2E5D0, false);
        graphics.drawString(font, tr("preview.add_mass", CargoTransferScreenSupport.formatDecimal(massDelta)),
            x + 112, 135, 0xFFFF7777, false);
        graphics.drawString(font, tr("info.integrity", Math.round(container.integrityRatio() * 100.0D)), x, 148, 0xFFF2E5D0, false);
        graphics.drawString(font, tr("preview.integrity_delta", deltaIntegrity), x + 112, 148,
            deltaIntegrity >= 0 ? 0xFF55DD66 : 0xFFFF5555, false);
        graphics.drawString(font, tr("info.durability", format(container.durability()), format(container.maxDurability())), x, 161, 0xFFF2E5D0, false);
        int total = option == null ? 0 : option.totalPrice(units);
        String status = feedback.isBlank() && requested > 0 ? transactionReason(quantity, option, units) : feedback;
        if (status.isBlank()) {
            graphics.drawString(font, tr("info.total_price", total), x,
                CargoTransferScreenSupport.TRANSACTION_STATUS_Y, 0xFFFFC36A, false);
        } else {
            graphics.drawString(font, shortText(status, 174), x,
                CargoTransferScreenSupport.TRANSACTION_STATUS_Y,
                !feedback.isBlank() && feedbackSuccess ? 0xFF55DD66
                    : quantity.overloaded() ? 0xFFFF5555 : 0xFFFFB06A, false);
        }
    }

    private void renderContainers(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = CargoTransferScreenSupport.RIGHT_X + 11;
        int y = CargoTransferScreenSupport.CONTAINER_LIST_Y;
        List<CargoLoadingTerminalMenu.ContainerEntry> entries = menu.getContainers();
        containerScroll = clampScroll(containerScroll, entries.size(), CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE);
        for (int i = containerScroll; i < Math.min(entries.size(),
            containerScroll + CargoTransferScreenSupport.CONTAINER_ROWS_VISIBLE); i++) {
            CargoLoadingTerminalMenu.ContainerEntry entry = entries.get(i);
            if (i == selectedContainerIndex) graphics.fill(x - 2, y - 3,
                CargoTransferScreenSupport.RIGHT_X + CargoTransferScreenSupport.RIGHT_W - 3,
                y + 24, 0xCC315D91);
            int color = entry.selectable() ? 0xFFF1E3CF : 0xFF958B80;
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

    private void loadSelected() {
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoLoadingTerminalMenu.LoadOption option = selectedOption();
        int requested = CargoTransferScreenSupport.parseQuantity(quantityBox.getValue());
        if (container == null || option == null || pendingShipId > 0L) return;
        CargoTransactionQuantity.Loading quantity = CargoTransactionQuantity.loading(requested,
            option.availableStock(), Math.max(0, container.capacity() - container.amount()));
        if (!option.selectable() || quantity.effectiveUnits() <= 0 || quantity.overloaded()) return;
        pendingShipId = container.shipId();
        pendingCargoGood = option.cargoGood();
        pendingUnits = quantity.effectiveUnits();
        feedback = tr("feedback.processing").getString();
        feedbackSuccess = false;
        updateButton();
        PacketDistributor.sendToServer(new TriggerCargoLoadingPacket(menu.getBlockPos(), container.shipId(),
            option.cargoGood(), requested));
    }

    public void setFeedback(String message, boolean success, int transferredUnits) {
        feedback = message == null ? "" : message;
        feedbackSuccess = success;
        int appliedUnits = transferredUnits > 0 ? transferredUnits : pendingUnits;
        if (success && pendingShipId > 0L) menu.applySuccessfulLoad(pendingShipId, pendingCargoGood, appliedUnits);
        pendingShipId = -1L;
        pendingCargoGood = "";
        pendingUnits = 0;
        updateButton();
    }

    private void updateButton() {
        if (loadButton == null || quantityBox == null) return;
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
        CargoLoadingTerminalMenu.LoadOption option = selectedOption();
        int requested = CargoTransferScreenSupport.parseQuantity(quantityBox.getValue());
        CargoTransactionQuantity.Loading quantity = container == null || option == null
            ? new CargoTransactionQuantity.Loading(0, false)
            : CargoTransactionQuantity.loading(requested, option.availableStock(),
                Math.max(0, container.capacity() - container.amount()));
        loadButton.active = !configMode && pendingShipId <= 0L && option != null && option.selectable()
            && quantity.effectiveUnits() > 0 && !quantity.overloaded();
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
            List<CargoLoadingTerminalMenu.LoadOption> values = menu.getGoodOptions();
            int index = stockScroll + (y - stockY) / CargoTransferScreenSupport.STOCK_ROW_H;
            if (index >= 0 && index < values.size()) {
                CargoLoadingTerminalMenu.LoadOption option = optionFor(values.get(index).cargoGood());
                if (option != null && option.selectable()) {
                    selectedCargoGood = option.cargoGood();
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
            stockScroll = clampScroll(stockScroll - (int) Math.signum(scrollY), menu.getGoodOptions().size(),
                CargoTransferScreenSupport.STOCK_ROWS_VISIBLE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private CargoLoadingTerminalMenu.ContainerEntry selectedContainer() {
        List<CargoLoadingTerminalMenu.ContainerEntry> values = menu.getContainers();
        return selectedContainerIndex >= 0 && selectedContainerIndex < values.size() ? values.get(selectedContainerIndex) : null;
    }

    private CargoLoadingTerminalMenu.LoadOption selectedMaterial() {
        if (selectedCargoGood.isBlank()) return null;
        CargoLoadingTerminalMenu.LoadOption current = optionFor(selectedCargoGood);
        if (current != null) return current;
        return menu.getGoodOptions().stream().filter(value -> value.cargoGood().equals(selectedCargoGood))
            .findFirst().orElse(null);
    }

    private CargoLoadingTerminalMenu.LoadOption selectedOption() {
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
        return container == null || selectedCargoGood.isBlank() ? null : menu.getOptions(container.shipId()).stream()
            .filter(value -> value.cargoGood().equals(selectedCargoGood)).findFirst().orElse(null);
    }

    private CargoLoadingTerminalMenu.LoadOption optionFor(String cargoGood) {
        CargoLoadingTerminalMenu.ContainerEntry container = selectedContainer();
        if (container == null) return null;
        return menu.getOptions(container.shipId()).stream().filter(value -> value.cargoGood().equals(cargoGood))
            .findFirst().orElse(null);
    }

    private String transactionReason(CargoTransactionQuantity.Loading quantity,
                                     CargoLoadingTerminalMenu.LoadOption option, int units) {
        if (quantity.overloaded()) return tr("reason.overload").getString();
        if (option != null && !option.selectable()) return reason(option.reason());
        if (option != null && units <= 0) return tr("reason.stock_empty").getString();
        return "";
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
        loadButton.visible = !visible;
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
    private void panel(GuiGraphics graphics, int x, int y, int width, int height) { UiSkin.drawCargoVersePanel(graphics, leftPos + x, topPos + y, width, height); }
    private static Component tr(String key, Object... args) { return Component.translatable(LANG + key, args); }
}
