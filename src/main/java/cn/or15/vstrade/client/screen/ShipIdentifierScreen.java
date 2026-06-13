package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.vstrade.client.preview.ShipSensorRangePreview;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.network.TriggerShipIdentifierBuybackPacket;
import cn.or15.vstrade.network.TriggerShipIdentifierScanPacket;
import cn.or15.vstrade.network.UpdateShipIdentifierConfigPacket;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class ShipIdentifierScreen extends AbstractContainerScreen<ShipIdentifierMenu> {
    private static final int BG_WIDTH = 286;
    private static final int BG_HEIGHT = 300;
    private static final String LANG = "screen.vs_trade.ship_identifier.";
    private static final ResourceLocation PANEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/ship_identifier_panel.png");
    private static final ResourceLocation INSET_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/ship_identifier_inset.png");

    private static final int RIGHT_COL_X = 208;
    private static final int RIGHT_COL_W = 64;
    private static final int MODE_BUTTON_Y = 8;
    private static final int SCAN_BUTTON_Y = 48;
    private static final int ADD_BUTTON_Y = 48;
    private static final int REMOVE_BUTTON_Y = 72;
    private static final int CLEAR_BUTTON_Y = 96;
    private static final int DELIVERY_LABEL_Y = 124;
    private static final int DELIVERY_BOX_Y = 136;
    private static final int RADIUS_LABEL_Y = 164;
    private static final int RADIUS_BOX_Y = 176;
    private static final int HEIGHT_LABEL_Y = 204;
    private static final int HEIGHT_BOX_Y = 216;
    private static final int OFFSET_LABEL_Y = 180;
    private static final int OFFSET_BOX_Y = 192;
    private static final int BUYBACK_BUTTON_Y = 80;
    private static final int APPLY_BUTTON_Y = 236;
    private static final int PREVIEW_BUTTON_Y = 260;

    private static final int USE_LIST_X = 14;
    private static final int USE_LIST_Y = 32;
    private static final int USE_LIST_W = 180;
    private static final int USE_ROW_H = 28;
    private static final int USE_ROWS_VISIBLE = 5;

    private static final int EDIT_LIST_X = 14;
    private static final int EDIT_LIST_Y = 96;
    private static final int EDIT_LIST_W = 180;
    private static final int EDIT_ROW_H = 20;
    private static final int EDIT_ROWS_VISIBLE = 4;

    private boolean configMode;

    private EditBox addTaskBox;
    private EditBox deliveryPointIdBox;
    private EditBox buyTypeMultipliersBox;
    private EditBox marketIdBox;
    private EditBox scanOffsetXBox;
    private EditBox scanOffsetYBox;
    private EditBox scanOffsetZBox;
    private EditBox radiusBox;
    private EditBox heightBox;

    private Button modeButton;
    private Button addButton;
    private Button removeButton;
    private Button clearButton;
    private Button scanButton;
    private Button buybackButton;
    private Button applyButton;
    private Button previewButton;

    private List<PreviewEntry> previewEntries = List.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;

    private final List<Long> editTaskIds = new ArrayList<>();
    private List<TaskListEntry> taskPoolEntries = List.of();
    private int selectedTaskPoolIndex = -1;
    private int taskPoolScrollOffset = 0;

    public ShipIdentifierScreen(ShipIdentifierMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = BG_WIDTH;
        this.imageHeight = BG_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        this.configMode = false;

        this.addTaskBox = makeField(left + 14, top + 32, 180, "", 2048);
        this.deliveryPointIdBox = makeField(left + RIGHT_COL_X, top + DELIVERY_BOX_Y, RIGHT_COL_W, this.menu.getDeliveryPointId(), 64);
        this.buyTypeMultipliersBox = makeField(left + 14, top + 228, 180, this.menu.getBuyTypeMultipliersRaw(), 512);
        this.marketIdBox = makeField(left + 14, top + 264, 180, this.menu.getMarketId(), 64);
        this.scanOffsetXBox = makeOffsetField(left + 14, top + OFFSET_BOX_Y, this.menu.getScanOffsetX());
        this.scanOffsetYBox = makeOffsetField(left + 76, top + OFFSET_BOX_Y, this.menu.getScanOffsetY());
        this.scanOffsetZBox = makeOffsetField(left + 138, top + OFFSET_BOX_Y, this.menu.getScanOffsetZ());
        this.radiusBox = makeNumericField(left + RIGHT_COL_X, top + RADIUS_BOX_Y, this.menu.getRadius());
        this.heightBox = makeNumericField(left + RIGHT_COL_X, top + HEIGHT_BOX_Y, this.menu.getHeight());

        this.modeButton = this.addRenderableWidget(Button.builder(tr("button.config"), button -> toggleMode())
            .pos(left + RIGHT_COL_X, top + MODE_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.scanButton = this.addRenderableWidget(Button.builder(tr("button.scan"), button -> scanNow())
            .pos(left + RIGHT_COL_X, top + SCAN_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add"), button -> addTasks())
            .pos(left + RIGHT_COL_X, top + ADD_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove"), button -> removeSelectedTask())
            .pos(left + RIGHT_COL_X, top + REMOVE_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.clearButton = this.addRenderableWidget(Button.builder(tr("button.clear"), button -> clearSettings())
            .pos(left + RIGHT_COL_X, top + CLEAR_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.buybackButton = this.addRenderableWidget(Button.builder(tr("button.buyback"), button -> buybackSelected())
            .pos(left + RIGHT_COL_X, top + BUYBACK_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.applyButton = this.addRenderableWidget(Button.builder(tr("button.apply"), button -> applySettings())
            .pos(left + RIGHT_COL_X, top + APPLY_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.previewButton = this.addRenderableWidget(Button.builder(previewButtonLabel(), button -> togglePreview())
            .pos(left + RIGHT_COL_X, top + PREVIEW_BUTTON_Y).size(RIGHT_COL_W, 20).build());

        loadEditStateFromMenu();
        rebuildPreviewEntries();
        updateModeVisibility();
    }

    private EditBox makeField(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, 18, Component.empty());
        box.setValue(value == null ? "" : value);
        box.setMaxLength(maxLength);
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
        this.editTaskIds.clear();
        this.editTaskIds.addAll(TaskPanelTaskResolver.parseTaskIds(this.menu.getTaskIdsRaw()));
        rebuildTaskPoolEntries();
    }

    private void rebuildTaskPoolEntries() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (Long taskId : this.editTaskIds) {
            Task task = TaskPanelTaskResolver.resolveClientTask(taskId);
            if (task == null) {
                entries.add(new TaskListEntry(taskId, text("missing_cargo_definition", taskId), Icon.empty()));
            } else {
                entries.add(new TaskListEntry(taskId, task.getTitle().getString(), task.getIcon()));
            }
        }
        this.taskPoolEntries = entries;
        if (entries.isEmpty()) {
            this.selectedTaskPoolIndex = -1;
        } else {
            this.selectedTaskPoolIndex = Mth.clamp(this.selectedTaskPoolIndex, 0, entries.size() - 1);
        }
        clampTaskPoolScroll();
    }

    private void rebuildPreviewEntries() {
        List<PreviewEntry> out = new ArrayList<>();
        for (ShipIdentifierMenu.BuybackPreviewEntry entry : this.menu.getPreviewEntries()) {
            Task task = TaskPanelTaskResolver.resolveClientTask(entry.taskId());
            Icon icon = task == null ? Icon.empty() : task.getIcon();
            String title = entry.title();
            if (title == null || title.isBlank()) {
                title = task == null ? ("货柜 " + entry.shipId()) : task.getTitle().getString();
            }
            out.add(new PreviewEntry(entry.shipId(), title, entry.subtitle(), icon));
        }
        this.previewEntries = out;
        this.selectedIndex = out.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, out.size() - 1);
        this.scrollOffset = 0;
    }

    private void toggleMode() {
        if (!canEdit()) {
            return;
        }
        this.configMode = !this.configMode;
        updateModeVisibility();
    }

    private void updateModeVisibility() {
        boolean editing = this.configMode && canEdit();
        this.addTaskBox.visible = editing;
        this.deliveryPointIdBox.visible = editing;
        this.buyTypeMultipliersBox.visible = editing;
        this.marketIdBox.visible = editing;
        this.scanOffsetXBox.visible = editing;
        this.scanOffsetYBox.visible = editing;
        this.scanOffsetZBox.visible = editing;
        this.radiusBox.visible = editing;
        this.heightBox.visible = editing;
        this.addButton.visible = editing;
        this.removeButton.visible = editing;
        this.clearButton.visible = editing;
        this.applyButton.visible = editing;
        this.previewButton.visible = editing;
        this.scanButton.visible = !editing;
        this.buybackButton.visible = !editing;
        this.modeButton.setMessage(editing ? tr("button.buyback") : tr("button.config"));
        refreshPreviewButton();
    }

    private void addTasks() {
        List<Long> incoming = TaskPanelTaskResolver.parseCargoSpawnTaskIdsFromDefinitionIdsForClient(value(this.addTaskBox));
        if (incoming.isEmpty()) {
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.sendSystemMessage(tr("message.no_cargo_definition"));
            }
            return;
        }

        boolean changed = false;
        for (Long taskId : incoming) {
            if (!this.editTaskIds.contains(taskId)) {
                this.editTaskIds.add(taskId);
                changed = true;
            }
        }

        if (changed) {
            rebuildTaskPoolEntries();
        } else if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.sendSystemMessage(tr("message.already_in_pool"));
        }
        this.addTaskBox.setValue("");
    }

    private void removeSelectedTask() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return;
        }

        long taskId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).taskId();
        this.editTaskIds.remove(taskId);
        if (this.selectedTaskPoolIndex >= this.editTaskIds.size()) {
            this.selectedTaskPoolIndex = this.editTaskIds.size() - 1;
        }
        rebuildTaskPoolEntries();
    }

    private void clearSettings() {
        this.addTaskBox.setValue("");
        this.editTaskIds.clear();
        this.selectedTaskPoolIndex = -1;
        this.taskPoolScrollOffset = 0;
        rebuildTaskPoolEntries();
    }

    private void scanNow() {
        PacketDistributor.sendToServer(new TriggerShipIdentifierScanPacket(this.menu.getBlockPos()));
    }

    private void buybackSelected() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.previewEntries.size()) {
            return;
        }
        PacketDistributor.sendToServer(new TriggerShipIdentifierBuybackPacket(
            this.menu.getBlockPos(),
            this.previewEntries.get(this.selectedIndex).shipId()
        ));
        this.onClose();
    }

    private void applySettings() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            return;
        }
        int radius = parseBox(this.radiusBox, sensor.getScanRadius());
        int height = parseBox(this.heightBox, sensor.getScanHeight());
        String deliveryPointId = parseText(this.deliveryPointIdBox, sensor.getDeliveryPointId(), 64);
        String buyTypeMultipliersRaw = parseText(this.buyTypeMultipliersBox, sensor.getBuyTypeMultipliersRaw(), 512);
        String marketId = parseText(this.marketIdBox, sensor.getMarketId(), 64);
        int scanOffsetX = parseOffsetBox(this.scanOffsetXBox, sensor.getScanOffsetX());
        int scanOffsetY = parseOffsetBox(this.scanOffsetYBox, sensor.getScanOffsetY());
        int scanOffsetZ = parseOffsetBox(this.scanOffsetZBox, sensor.getScanOffsetZ());
        String taskIdsRaw = TaskPanelTaskResolver.serializeTaskIds(this.editTaskIds);

        this.deliveryPointIdBox.setValue(deliveryPointId);
        this.buyTypeMultipliersBox.setValue(buyTypeMultipliersRaw);
        this.marketIdBox.setValue(marketId);
        this.scanOffsetXBox.setValue(String.valueOf(scanOffsetX));
        this.scanOffsetYBox.setValue(String.valueOf(scanOffsetY));
        this.scanOffsetZBox.setValue(String.valueOf(scanOffsetZ));
        this.radiusBox.setValue(String.valueOf(radius));
        this.heightBox.setValue(String.valueOf(height));

        PacketDistributor.sendToServer(new UpdateShipIdentifierConfigPacket(
            this.menu.getBlockPos(),
            deliveryPointId,
            buyTypeMultipliersRaw,
            marketId,
            taskIdsRaw,
            scanOffsetX,
            scanOffsetY,
            scanOffsetZ,
            radius,
            height
        ));
        updatePreview(scanOffsetX, scanOffsetY, scanOffsetZ, radius, height);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.configMode) {
            int relX = (int) mouseX - this.leftPos - EDIT_LIST_X;
            int relY = (int) mouseY - this.topPos - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                if (scrollY > 0) {
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset - 1);
                } else if (scrollY < 0) {
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset + 1);
                }
                return true;
            }
        } else if (this.previewEntries.size() > USE_ROWS_VISIBLE) {
            int relX = (int) mouseX - this.leftPos - USE_LIST_X;
            int relY = (int) mouseY - this.topPos - USE_LIST_Y;
            if (relX >= 0 && relX < USE_LIST_W && relY >= 0 && relY < USE_ROW_H * USE_ROWS_VISIBLE) {
                int maxOffset = Math.max(0, this.previewEntries.size() - USE_ROWS_VISIBLE);
                if (scrollY > 0) {
                    this.scrollOffset = Math.max(0, this.scrollOffset - 1);
                } else if (scrollY < 0) {
                    this.scrollOffset = Math.min(maxOffset, this.scrollOffset + 1);
                }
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
                int index = this.taskPoolScrollOffset + row;
                if (index >= 0 && index < this.taskPoolEntries.size()) {
                    this.selectedTaskPoolIndex = index;
                    return true;
                }
            }
        } else {
            int relX = (int) mouseX - this.leftPos - USE_LIST_X;
            int relY = (int) mouseY - this.topPos - USE_LIST_Y;
            if (relX >= 0 && relX < USE_LIST_W && relY >= 0 && relY < USE_ROW_H * USE_ROWS_VISIBLE) {
                int row = relY / USE_ROW_H;
                int index = this.scrollOffset + row;
                if (index >= 0 && index < this.previewEntries.size()) {
                    this.selectedIndex = index;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawPanel(graphics, PANEL_TEXTURE, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        UiSkin.drawInset(graphics, INSET_TEXTURE, this.leftPos + 8, this.topPos + 28, 188, this.imageHeight - 36);
        if (this.configMode) {
            graphics.fill(this.leftPos + EDIT_LIST_X, this.topPos + EDIT_LIST_Y, this.leftPos + EDIT_LIST_X + EDIT_LIST_W, this.topPos + EDIT_LIST_Y + EDIT_ROW_H * EDIT_ROWS_VISIBLE, 0xFF101010);
        } else {
            graphics.fill(this.leftPos + USE_LIST_X, this.topPos + USE_LIST_Y, this.leftPos + USE_LIST_X + USE_LIST_W, this.topPos + USE_LIST_Y + USE_ROW_H * USE_ROWS_VISIBLE, 0xFF101010);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 10, 6, 0xFFFFFF, false);
        if (this.configMode && canEdit()) {
            graphics.drawString(this.font, text("label.add_cargo_definition"), 14, 20, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.cargo_definition_hint"), 14, 56, 0xA9B7C6, false);
            graphics.drawString(this.font, text("label.buyback_list"), 14, 84, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.delivery_point_id"), RIGHT_COL_X, DELIVERY_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.buy_type_multipliers"), 14, 216, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.market_id"), 14, 252, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.scan_offset"), 14, OFFSET_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("axis.x"), 14, OFFSET_BOX_Y - 10, 0xA9B7C6, false);
            graphics.drawString(this.font, text("axis.y"), 76, OFFSET_BOX_Y - 10, 0xA9B7C6, false);
            graphics.drawString(this.font, text("axis.z"), 138, OFFSET_BOX_Y - 10, 0xA9B7C6, false);
            graphics.drawString(this.font, text("label.radius"), RIGHT_COL_X, RADIUS_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.height"), RIGHT_COL_X, HEIGHT_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.preview"), RIGHT_COL_X, PREVIEW_BUTTON_Y - 12, 0xC8D6F0, false);
            drawTaskPool(graphics);
        } else {
            graphics.drawString(this.font, text("label.available_cargo"), 14, 20, 0xC8D6F0, false);
            drawPreviewList(graphics);
            drawFooter(graphics);
        }
    }

    private void drawTaskPool(GuiGraphics graphics) {
        for (int i = 0; i < EDIT_ROWS_VISIBLE; i++) {
            int index = this.taskPoolScrollOffset + i;
            int x = EDIT_LIST_X;
            int y = EDIT_LIST_Y + i * EDIT_ROW_H;
            boolean selected = index == this.selectedTaskPoolIndex;
            int bg = selected ? 0xFF355A8A : 0xFF202020;
            graphics.fill(x, y, x + EDIT_LIST_W, y + EDIT_ROW_H - 2, bg);

            if (index >= this.taskPoolEntries.size()) {
                continue;
            }

            TaskListEntry entry = this.taskPoolEntries.get(index);
            if (!entry.icon().isEmpty()) {
                entry.icon().draw(graphics, x + 2, y + 2, 16, 16);
            }
            graphics.drawString(this.font, trim(entry.title(), 148), x + 22, y + 5, 0xFFFFFF, false);
        }
    }

    private void drawPreviewList(GuiGraphics graphics) {
        for (int i = 0; i < USE_ROWS_VISIBLE; i++) {
            int index = this.scrollOffset + i;
            int x = USE_LIST_X;
            int y = USE_LIST_Y + i * USE_ROW_H;
            boolean selected = index == this.selectedIndex;
            int bg = selected ? 0xFF355A8A : 0xFF202020;
            graphics.fill(x, y, x + USE_LIST_W, y + USE_ROW_H - 2, bg);
            if (index >= this.previewEntries.size()) {
                continue;
            }

            PreviewEntry entry = this.previewEntries.get(index);
            if (!entry.icon().isEmpty()) {
                entry.icon().draw(graphics, x + 2, y + 4, 16, 16);
            }
            graphics.drawString(this.font, trim(entry.title(), 148), x + 22, y + 4, 0xFFFFFF, false);
            graphics.drawString(this.font, trim(entry.subtitle(), 148), x + 22, y + 15, 0xE6D38B, false);
        }
    }

    private void drawFooter(GuiGraphics graphics) {
        int baseY = 196;
        graphics.drawString(this.font, trim(text("footer.delivery_point_id", safe(this.menu.getDeliveryPointId())), 180), 14, baseY, 0xC8D6F0, false);
        graphics.drawString(this.font, trim(text("footer.buy_type_multipliers", safe(this.menu.getBuyTypeMultipliersRaw())), 180), 14, baseY + 12, 0xC8D6F0, false);
        graphics.drawString(this.font, trim(text("footer.market_id", effectiveMarketLabel()), 180), 14, baseY + 24, 0xC8D6F0, false);
        graphics.drawString(this.font, text("footer.offset", this.menu.getScanOffsetX(), this.menu.getScanOffsetY(), this.menu.getScanOffsetZ()), 14, baseY + 36, 0xC8D6F0, false);
        graphics.drawString(this.font, text("footer.range_height", this.menu.getRadius(), this.menu.getHeight()), 14, baseY + 48, 0xC8D6F0, false);
    }

    private String effectiveMarketLabel() {
        String marketId = safe(this.menu.getMarketId());
        if (!marketId.isBlank()) {
            return marketId;
        }
        return this.menu.getBlockPos().getX() + "," + this.menu.getBlockPos().getY() + "," + this.menu.getBlockPos().getZ();
    }

    private AbstractShipSensorBlockEntity getSensor() {
        if (this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        BlockEntity blockEntity = this.minecraft.level.getBlockEntity(this.menu.getBlockPos());
        return blockEntity instanceof AbstractShipSensorBlockEntity sensor ? sensor : null;
    }

    private boolean canEdit() {
        return this.minecraft != null && this.minecraft.player != null && this.minecraft.player.getAbilities().instabuild;
    }

    private String parseText(EditBox box, String fallback, int maxLength) {
        if (box == null) {
            return safe(fallback);
        }
        String value = safe(box.getValue());
        if (value.length() > maxLength) {
            value = value.substring(0, maxLength);
        }
        return value;
    }

    private int parseBox(EditBox box, int fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(box.getValue());
            return Math.max(1, Math.min(64, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private int parseOffsetBox(EditBox box, int fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(box.getValue());
            return Mth.clamp(value, -64, 64);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void togglePreview() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos())) {
            ShipSensorRangePreview.clear();
        } else {
            int radius = parseBox(this.radiusBox, sensor.getScanRadius());
            int height = parseBox(this.heightBox, sensor.getScanHeight());
            int scanOffsetX = parseOffsetBox(this.scanOffsetXBox, sensor.getScanOffsetX());
            int scanOffsetY = parseOffsetBox(this.scanOffsetYBox, sensor.getScanOffsetY());
            int scanOffsetZ = parseOffsetBox(this.scanOffsetZBox, sensor.getScanOffsetZ());
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), scanOffsetX, scanOffsetY, scanOffsetZ, radius, height);
        }
        refreshPreviewButton();
    }

    private void updatePreview(int scanOffsetX, int scanOffsetY, int scanOffsetZ, int radius, int height) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos())) {
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), scanOffsetX, scanOffsetY, scanOffsetZ, radius, height);
        }
        refreshPreviewButton();
    }

    private void refreshPreviewButton() {
        if (this.previewButton == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        this.previewButton.setMessage(previewButtonLabel());
    }

    private Component previewButtonLabel() {
        boolean active = this.minecraft != null
            && this.minecraft.level != null
            && ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos());
        return active ? tr("button.hide") : tr("button.show");
    }

    private void clampTaskPoolScroll() {
        int maxOffset = Math.max(0, this.taskPoolEntries.size() - EDIT_ROWS_VISIBLE);
        this.taskPoolScrollOffset = Mth.clamp(this.taskPoolScrollOffset, 0, maxOffset);
    }

    private void setTaskPoolScrollOffset(int newOffset) {
        int maxOffset = Math.max(0, this.taskPoolEntries.size() - EDIT_ROWS_VISIBLE);
        this.taskPoolScrollOffset = Mth.clamp(newOffset, 0, maxOffset);
    }

    private String value(EditBox box) {
        return box == null ? "" : box.getValue().trim();
    }

    private String trim(String text, int width) {
        return this.font.width(text) <= width ? text : this.font.plainSubstrByWidth(text, width);
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

    private record PreviewEntry(long shipId, String title, String subtitle, Icon icon) {
    }

    private record TaskListEntry(long taskId, String title, Icon icon) {
    }
}

