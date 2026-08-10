package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import cn.or15.cargoverse.network.TriggerShipIdentifierBuybackPacket;
import cn.or15.cargoverse.network.TriggerShipIdentifierScanPacket;
import cn.or15.cargoverse.network.UpdateShipIdentifierConfigPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import cn.or15.cargoverse.client.screen.ShipIdentifierListItems.PreviewEntry;

import static cn.or15.cargoverse.client.screen.CargoTerminalScreenSupport.*;
import static cn.or15.cargoverse.client.screen.ShipIdentifierScreenLayout.*;

public class ShipIdentifierScreen extends AbstractContainerScreen<ShipIdentifierMenu> {
    private static final String LANG = "screen.cargoverse.sell_terminal.";

    private boolean configMode;
    private final CargoIconTooltipState iconTooltips = new CargoIconTooltipState();

    private EditBox addTaskBox;
    private EditBox tradePointIdBox;
    private EditBox priceTypeBox;
    private EditBox priceMultiplierBox;
    private EditBox scanOffsetXBox;
    private EditBox scanOffsetYBox;
    private EditBox scanOffsetZBox;
    private EditBox widthXBox;
    private EditBox widthYBox;
    private EditBox widthZBox;

    private Button modeButton;
    private Button addButton;
    private Button removeButton;
    private Button scanButton;
    private Button buybackButton;
    private Button exitEditButton;
    private Button previewButton;
    private Button addPriceMultiplierButton;
    private Button removePriceMultiplierButton;

    private final ShipIdentifierScreenState state = new ShipIdentifierScreenState(USE_ROWS_VISIBLE);
    private final ShipIdentifierUsePanel usePanel;
    private final ShipIdentifierRangePreviewController rangePreview;

    public ShipIdentifierScreen(ShipIdentifierMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.usePanel = new ShipIdentifierUsePanel(menu, this.state, this.iconTooltips);
        this.rangePreview = new ShipIdentifierRangePreviewController(menu.getBlockPos());
        CargoVerseGuiScaleGuard.acquire(BG_WIDTH, BG_HEIGHT);
        this.imageWidth = BG_WIDTH;
        this.imageHeight = BG_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void removed() {
        super.removed();
        CargoVerseGuiScaleGuard.release();
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        this.configMode = false;

        this.addTaskBox = makeField(left + ADMIN_FIELD_X, top + ADMIN_DEFINITION_Y, ADMIN_FIELD_W, "", 256);
        this.tradePointIdBox = makeField(left + ADMIN_FIELD_X, top + ADMIN_TRADE_POINT_Y, ADMIN_FIELD_W, this.menu.getTradePointId(), 64);
        this.priceTypeBox = makeField(left + BUY_TYPE_X, top + BUY_TYPE_Y, 105, "", 128);
        this.priceMultiplierBox = makeField(left + PRICE_MULTIPLIER_X, top + PRICE_MULTIPLIER_Y, 50, "1.0", 16);
        this.priceMultiplierBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}(\\.\\d{0,4})?"));
        this.scanOffsetXBox = makeOffsetField(left + ADMIN_FIELD_X, top + ADMIN_OFFSET_Y, this.menu.getScanOffsetX());
        this.scanOffsetYBox = makeOffsetField(left + ADMIN_FIELD_X + 116, top + ADMIN_OFFSET_Y, this.menu.getScanOffsetY());
        this.scanOffsetZBox = makeOffsetField(left + ADMIN_FIELD_X + 232, top + ADMIN_OFFSET_Y, this.menu.getScanOffsetZ());
        this.widthXBox = makeNumericField(left + ADMIN_FIELD_X, top + ADMIN_SIZE_Y, this.menu.getWidthX());
        this.widthYBox = makeNumericField(left + ADMIN_FIELD_X + 116, top + ADMIN_SIZE_Y, this.menu.getWidthY());
        this.widthZBox = makeNumericField(left + ADMIN_FIELD_X + 232, top + ADMIN_SIZE_Y, this.menu.getWidthZ());

        this.modeButton = this.addRenderableWidget(Button.builder(tr("button.config"), button -> toggleMode())
            .pos(left + USE_CONFIG_BUTTON_X, top + USE_CONFIG_BUTTON_Y).size(72, 20).build());
        this.scanButton = this.addRenderableWidget(Button.builder(tr("button.scan"), button -> scanNow())
            .pos(left + USE_SCAN_BUTTON_X, top + USE_SCAN_BUTTON_Y).size(73, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add"), button -> addTasks())
            .pos(left + EDIT_LIST_X + 77, top + ADD_BUTTON_Y).size(76, 18).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove"), button -> removeSelectedTask())
            .pos(left + EDIT_LIST_X, top + REMOVE_BUTTON_Y).size(75, 18).build());
        this.buybackButton = this.addRenderableWidget(Button.builder(tr("button.buyback"), button -> buybackSelected())
            .pos(left + USE_BUYBACK_BUTTON_X, top + USE_BUYBACK_BUTTON_Y).size(148, 20).build());
        this.exitEditButton = this.addRenderableWidget(Button.builder(tr("button.exit_edit"), button -> exitEditMode())
            .pos(left + ADMIN_FIELD_X + 232, top + 290).size(112, 20).build());
        this.previewButton = this.addRenderableWidget(Button.builder(previewButtonLabel(), button -> togglePreview())
            .pos(left + ADMIN_FIELD_X, top + 290).size(112, 20).build());
        this.addPriceMultiplierButton = this.addRenderableWidget(Button.builder(tr("button.add_multiplier"), button -> addPriceMultiplier())
            .pos(left + 313, top + 320).size(52, 16).build());
        this.removePriceMultiplierButton = this.addRenderableWidget(Button.builder(tr("button.remove_multiplier"), button -> removeSelectedPriceMultiplier())
            .pos(left + 369, top + 320).size(56, 16).build());

        loadEditStateFromMenu();
        rebuildPreviewEntries();
        updateModeVisibility();
    }

    private EditBox makeField(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, 18, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        this.addRenderableWidget(box);
        return box;
    }

    private EditBox makeNumericField(int x, int y, int value) {
        EditBox box = makeField(x, y, 56, String.valueOf(value), 2);
        box.setFilter(text -> text.isEmpty() || text.matches("\\d{0,2}"));
        return box;
    }

    private EditBox makeOffsetField(int x, int y, int value) {
        EditBox box = makeField(x, y, 54, String.valueOf(value), 4);
        box.setFilter(text -> text.isEmpty() || text.matches("-?\\d{0,3}"));
        return box;
    }

    private void loadEditStateFromMenu() {
        this.state.resetEditState(this::cargoSnapshotFor,
            id -> text("missing_cargo_definition", id));
    }

private void addPriceMultiplier() {
        this.state.addPriceMultiplier(value(this.priceTypeBox), value(this.priceMultiplierBox));
    }

    private void removeSelectedPriceMultiplier() {
        this.state.removeSelectedMultiplier();
    }

private void rebuildPreviewEntries() {
        this.state.rebuildPreviews(this.menu);
        refreshBuybackButton();
    }

    private void toggleMode() {
        if (!canEdit()) {
            return;
        }
        this.configMode = !this.configMode;
        updateModeVisibility();
    }

    private void exitEditMode() {
        applySettings();
        this.configMode = false;
        rebuildPreviewEntries();
        updateModeVisibility();
    }

    private void updateModeVisibility() {
        boolean editing = this.configMode && canEdit();
        this.addTaskBox.visible = false;
        this.tradePointIdBox.visible = editing;
        this.priceTypeBox.visible = false;
        this.priceMultiplierBox.visible = false;
        this.scanOffsetXBox.visible = editing;
        this.scanOffsetYBox.visible = editing;
        this.scanOffsetZBox.visible = editing;
        this.widthXBox.visible = editing;
        this.widthYBox.visible = editing;
        this.widthZBox.visible = editing;
        this.addButton.visible = false;
        this.removeButton.visible = false;
        this.exitEditButton.visible = editing;
        this.previewButton.visible = editing;
        this.addPriceMultiplierButton.visible = false;
        this.removePriceMultiplierButton.visible = false;
        this.scanButton.visible = !editing;
        this.buybackButton.visible = !editing;
        this.modeButton.visible = canEdit() && !editing;
        this.modeButton.setMessage(editing ? tr("button.buyback") : tr("button.config"));
        refreshBuybackButton();
        refreshPreviewButton();
    }

    private void addTasks() {
        List<String> incoming = CargoDefinitionSelection.parseCargoDefinitionIds(value(this.addTaskBox));
        if (incoming.isEmpty()) {
            setFeedback(text("message.no_cargo_definition"), false);
            return;
        }

        if (!this.state.addTasks(incoming, this::cargoSnapshotFor,
            id -> text("missing_cargo_definition", id))) {
            setFeedback(text("message.already_in_pool"), false);
        }
        this.addTaskBox.setValue("");
    }

    private void removeSelectedTask() {
        this.state.removeSelectedTask(this::cargoSnapshotFor,
            id -> text("missing_cargo_definition", id));
    }

    private void scanNow() {
        PacketDistributor.sendToServer(new TriggerShipIdentifierScanPacket(this.menu.getBlockPos()));
    }

    private void buybackSelected() {
        PreviewEntry selected = this.state.selectedPreview();
        if (selected == null) return;
        if (!selected.isAvailable()) {
            return;
        }
        setFeedback(text("feedback.processing"), true);
        PacketDistributor.sendToServer(new TriggerShipIdentifierBuybackPacket(
            this.menu.getBlockPos(),
            selected.shipId()
        ));
    }

    public void setFeedback(String message, boolean success) {
        this.state.feedback(message, success);
    }

    private void applySettings() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            return;
        }
        int widthX = parseBox(this.widthXBox, sensor.getScanWidthX());
        int widthY = parseBox(this.widthYBox, sensor.getScanWidthY());
        int widthZ = parseBox(this.widthZBox, sensor.getScanWidthZ());
        String tradePointId = parseText(this.tradePointIdBox, sensor.getTradePointId(), 64);
        int scanOffsetX = parseOffsetBox(this.scanOffsetXBox, sensor.getScanOffsetX());
        int scanOffsetY = parseOffsetBox(this.scanOffsetYBox, sensor.getScanOffsetY());
        int scanOffsetZ = parseOffsetBox(this.scanOffsetZBox, sensor.getScanOffsetZ());

        this.tradePointIdBox.setValue(tradePointId);
        this.scanOffsetXBox.setValue(String.valueOf(scanOffsetX));
        this.scanOffsetYBox.setValue(String.valueOf(scanOffsetY));
        this.scanOffsetZBox.setValue(String.valueOf(scanOffsetZ));
        this.widthXBox.setValue(String.valueOf(widthX));
        this.widthYBox.setValue(String.valueOf(widthY));
        this.widthZBox.setValue(String.valueOf(widthZ));

        PacketDistributor.sendToServer(new UpdateShipIdentifierConfigPacket(
            this.menu.getBlockPos(),
            tradePointId,
            scanOffsetX,
            scanOffsetY,
            scanOffsetZ,
            widthX,
            widthY,
            widthZ
        ));
        updatePreview(scanOffsetX, scanOffsetY, scanOffsetZ, widthX, widthY, widthZ);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.configMode && isDescriptionArea(mouseX, mouseY)) {
            scrollDescription(scrollY, selectedPreviewEntry());
            return true;
        }
        if (this.configMode) {
            int relX = (int) mouseX - this.leftPos - EDIT_LIST_X;
            int relY = (int) mouseY - this.topPos - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                if (scrollY > 0) {
                    this.state.setTaskOffset(this.state.taskOffset() - 1);
                } else if (scrollY < 0) {
                    this.state.setTaskOffset(this.state.taskOffset() + 1);
                }
                return true;
            }
        } else if (this.state.previews().size() > USE_ROWS_VISIBLE) {
            CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                this.state.useScroll().setItemCount(this.state.previews().size());
                this.state.useScroll().scroll(scrollY);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.configMode) {
            int relX = (int) mouseX - this.leftPos - EDIT_LIST_X;
            int relY = (int) mouseY - this.topPos - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                int row = relY / EDIT_ROW_H;
                int index = this.state.taskOffset() + row;
                if (index >= 0 && index < this.state.taskPool().size()) {
                    this.state.selectTask(index);
                    return true;
                }
            }
        } else {
            CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                int row = relY / USE_ROW_H;
                int index = this.state.useScroll().indexAt(relY, USE_ROW_H);
                if (index >= 0 && index < this.state.previews().size()) {
                    this.state.selectPreview(index);
                    refreshBuybackButton();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.getFocused() instanceof EditBox box && box.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            if (box.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && !this.configMode && isDescriptionArea(mouseX, mouseY) && Math.abs(dragY) >= 1.0D) {
            scrollDescription(dragY > 0 ? 1.0D : -1.0D, selectedPreviewEntry());
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.configMode) {
            blitPanel(graphics, ADMIN_PANEL_X, ADMIN_PANEL_Y, ADMIN_PANEL_W, ADMIN_PANEL_H);
        } else {
            blitPanel(graphics, USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H);
            blitPanel(graphics, USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H);
            blitPanel(graphics, USE_MODEL_X, USE_ACCEPTED_TYPES_Y, USE_MODEL_W, USE_ACCEPTED_TYPES_H);
            blitPanel(graphics, USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.iconTooltips.clear();
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.iconTooltips.render(graphics, this.font, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.configMode && canEdit()) {
            graphics.drawString(this.font, text("label.terminal_settings"), ADMIN_FIELD_X, 52, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.tradePointId"), ADMIN_FIELD_X, ADMIN_TRADE_POINT_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.scan_offset"), ADMIN_FIELD_X, ADMIN_OFFSET_Y - 27, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.x"), ADMIN_FIELD_X, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.y"), ADMIN_FIELD_X + 116, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.z"), ADMIN_FIELD_X + 232, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.scan_size"), ADMIN_FIELD_X, ADMIN_SIZE_Y - 27, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.x"), ADMIN_FIELD_X, ADMIN_SIZE_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.y"), ADMIN_FIELD_X + 116, ADMIN_SIZE_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.z"), ADMIN_FIELD_X + 232, ADMIN_SIZE_Y - 13, 0xFFFFFF, false);
        } else {
            this.usePanel.render(graphics, this.font, this.leftPos, this.topPos, mouseX, mouseY);
        }
    }

private boolean isDescriptionArea(double mouseX, double mouseY) {
        return this.usePanel.isDescriptionArea(mouseX, mouseY, this.leftPos, this.topPos);
    }

    private void scrollDescription(double scrollY, PreviewEntry selected) {
        this.usePanel.scrollDescription(this.font, scrollY);
    }

    private void blitPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + x, this.topPos + y, width, height);
    }

private AbstractShipSensorBlockEntity getSensor() {
        if (this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        BlockEntity blockEntity = this.minecraft.level.getBlockEntity(this.menu.getBlockPos());
        return blockEntity instanceof AbstractShipSensorBlockEntity sensor ? sensor : null;
    }

    private boolean canEdit() {
        return this.menu.isAdminMode();
    }

    private String parseText(EditBox box, String fallback, int maxLength) {
        return CargoTerminalScreenSupport.parseText(box, fallback, maxLength);
    }

    private int parseBox(EditBox box, int fallback) {
        return CargoTerminalScreenSupport.parseInt(box, fallback, 1, 64);
    }

    private int parseOffsetBox(EditBox box, int fallback) {
        return CargoTerminalScreenSupport.parseInt(box, fallback, -64, 64);
    }

    private void togglePreview() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        this.rangePreview.toggle(this.minecraft, sensor,
            this.scanOffsetXBox, this.scanOffsetYBox, this.scanOffsetZBox,
            this.widthXBox, this.widthYBox, this.widthZBox);
        refreshPreviewButton();
    }

    private void updatePreview(int scanOffsetX, int scanOffsetY, int scanOffsetZ, int widthX, int widthY, int widthZ) {
        this.rangePreview.update(this.minecraft, scanOffsetX, scanOffsetY, scanOffsetZ, widthX, widthY, widthZ);
        refreshPreviewButton();
    }

    private void refreshPreviewButton() {
        if (this.previewButton == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        this.previewButton.setMessage(previewButtonLabel());
    }

    private void refreshBuybackButton() {
        if (this.buybackButton == null) {
            return;
        }
        PreviewEntry selected = selectedPreviewEntry();
        this.buybackButton.active = !this.configMode && selected != null && selected.isAvailable();
    }

    private Component previewButtonLabel() {
        return this.rangePreview.buttonLabel(this.minecraft);
    }

private PreviewEntry selectedPreviewEntry() {
        return this.state.selectedPreview();
    }

    private CargoInstanceSnapshot cargoSnapshotFor(String cargoDefinitionId) {
        if (cargoDefinitionId == null || cargoDefinitionId.isBlank()) return CargoInstanceSnapshot.EMPTY;
        for (ShipIdentifierMenu.BuybackPreviewEntry entry : this.menu.getPreviewEntries()) {
            if (cargoDefinitionId.equals(entry.cargoDefinitionId())) return entry.snapshot();
        }
        return CargoInstanceSnapshot.EMPTY;
    }

    private String value(EditBox box) {
        return CargoTerminalScreenSupport.value(box);
    }

private String safe(String value) {
        return CargoTerminalScreenSupport.safe(value);
    }

private static Component tr(String key, Object... args) {
        return CargoTerminalScreenSupport.tr(LANG, key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

}

