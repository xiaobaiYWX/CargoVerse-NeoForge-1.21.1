package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.network.TriggerCargoSpawnerPurchasePacket;
import cn.or15.cargoverse.network.UpdateCargoSpawnerConfigPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;

import cn.or15.cargoverse.client.screen.CargoSpawnerListItems.TaskListEntry;

import static cn.or15.cargoverse.client.screen.CargoSpawnerScreenLayout.*;

public class CargoSpawnerScreen extends AbstractContainerScreen<CargoSpawnerMenu> {
    private static final String LANG = "screen.cargoverse.buy_terminal.";
    private boolean configMode;

    private EditBox tradePointIdBox;
    private EditBox spawnOffsetXBox;
    private EditBox spawnOffsetYBox;
    private EditBox spawnOffsetZBox;
    private EditBox addTaskBox;
    private EditBox displayCountBox;
    private EditBox selectedWeightBox;

    private Button modeButton;
    private Button buyButton;
    private Button addButton;
    private Button saveWeightButton;
    private Button removeButton;
    private Button exitEditButton;

    private CargoVerticalScrollSlider taskPoolSlider;

    private final CargoSpawnerScreenState state = new CargoSpawnerScreenState(USE_ROWS_VISIBLE);
    private final CargoIconTooltipState iconTooltips = new CargoIconTooltipState();
    private final CargoSpawnerUsePanel usePanel;
    private final CargoSpawnerConfigAccess configAccess;

    public CargoSpawnerScreen(CargoSpawnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.usePanel = new CargoSpawnerUsePanel(menu, this.state, this.iconTooltips);
        this.configAccess = new CargoSpawnerConfigAccess(menu);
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

        this.spawnOffsetXBox = makeOffsetField(left + ADMIN_FIELD_X, top + ADMIN_OFFSET_Y, initialSpawnOffsetX());
        this.spawnOffsetYBox = makeOffsetField(left + ADMIN_FIELD_X + 104, top + ADMIN_OFFSET_Y, initialSpawnOffsetY());
        this.spawnOffsetZBox = makeOffsetField(left + ADMIN_FIELD_X + 208, top + ADMIN_OFFSET_Y, initialSpawnOffsetZ());
        this.tradePointIdBox = makeField(left + ADMIN_FIELD_X, top + ADMIN_TRADE_POINT_Y, ADMIN_FIELD_W, initialTradePointId(), 64);
        this.addTaskBox = makeField(left + ADMIN_FIELD_X, top + ADMIN_DEFINITION_Y, ADMIN_FIELD_W, "", 256);

        this.displayCountBox = makeField(left + EDIT_LIST_X + 1, top + DISPLAY_BOX_Y, 72, String.valueOf(initialDisplayCount()), 2);
        this.displayCountBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,2}"));

        this.selectedWeightBox = makeField(left + EDIT_LIST_X + 1, top + WEIGHT_BOX_Y, 72, "1", 4);
        this.selectedWeightBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}"));
        this.modeButton = this.addRenderableWidget(Button.builder(tr("button.config"), button -> toggleMode())
            .pos(left + USE_CONFIG_BUTTON_X, top + USE_CONFIG_BUTTON_Y).size(72, 20).build());
        this.buyButton = this.addRenderableWidget(Button.builder(tr("button.buy"), button -> purchaseSelectedTask())
            .pos(left + USE_BUY_BUTTON_X, top + USE_BUY_BUTTON_Y).size(148, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add_cargo"), button -> addTasks())
            .pos(left + EDIT_LIST_X + 77, top + ADD_BUTTON_Y).size(76, 18).build());
        this.saveWeightButton = this.addRenderableWidget(Button.builder(tr("button.save_weight"), button -> saveSelectedWeight())
            .pos(left + EDIT_LIST_X + 77, top + SAVE_BUTTON_Y).size(76, 20).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove_cargo"), button -> removeSelectedTask())
            .pos(left + EDIT_LIST_X, top + REMOVE_BUTTON_Y).size(75, 18).build());
        this.exitEditButton = this.addRenderableWidget(Button.builder(tr("button.exit_edit"), button -> exitEditMode())
            .pos(left + ADMIN_FIELD_X + 208, top + 270).size(96, 20).build());

        this.taskPoolSlider = this.addRenderableWidget(new CargoVerticalScrollSlider(left + EDIT_LIST_X + EDIT_LIST_W + 2, top + EDIT_LIST_Y, 10, EDIT_LIST_H, this::setTaskPoolScrollOffset));

        loadEditStateFromBlockEntity();
        rebuildDisplayedTasks();
        updateModeVisibility();
    }

    private EditBox makeField(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, 18, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value);
        this.addRenderableWidget(box);
        return box;
    }

    private EditBox makeOffsetField(int x, int y, int value) {
        EditBox box = makeField(x, y, 54, String.valueOf(value), 4);
        box.setFilter(text -> text.isEmpty() || text.matches("-?\\d{0,3}"));
        return box;
    }

    private void loadEditStateFromBlockEntity() {
        this.state.loadEdit(initialCargoDefinitionIdsRaw(), initialWeightsRaw(), this.menu,
            id -> text("missing_cargo_definition", id));
        this.displayCountBox.setValue(String.valueOf(initialDisplayCount()));
        syncTaskControls();
    }

    private void rebuildDisplayedTasks() {
        this.state.rebuildDisplayed(this.menu, id -> text("missing_cargo_definition", id));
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
        rebuildDisplayedTasks();
        updateModeVisibility();
    }

    private void purchaseSelectedTask() {
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected == null || isLocked(selected)) {
            return;
        }
        PacketDistributor.sendToServer(
            new TriggerCargoSpawnerPurchasePacket(this.menu.getBlockPos(), selected.saleSlotKey())
        );
    }

    public static void handleStockUpdate(BlockPos pos, Map<String, Integer> remainingStocks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CargoSpawnerScreen screen && screen.menu.getBlockPos().equals(pos)) {
            screen.applyStockUpdate(remainingStocks);
        }
    }

    private void applyStockUpdate(Map<String, Integer> remainingStocks) {
        this.state.applyStocks(remainingStocks, this.menu);
        updateBuyButtonState();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateBuyButtonState();
    }

private void addTasks() {
        List<String> incoming = CargoDefinitionSelection.parseCargoDefinitionIds(value(this.addTaskBox));
        if (incoming.isEmpty()) {
            return;
        }

        this.state.addTasks(incoming, this.menu, id -> text("missing_cargo_definition", id));
        syncTaskControls();
        this.addTaskBox.setValue("");
    }

    private void saveSelectedWeight() {
        int weight = CargoTerminalScreenSupport.parseInt(this.selectedWeightBox, 1, 1, Integer.MAX_VALUE);
        this.state.saveSelectedWeight(weight, this.menu, id -> text("missing_cargo_definition", id));
        syncTaskControls();
    }

    private void removeSelectedTask() {
        this.state.removeSelectedTask(this.menu, id -> text("missing_cargo_definition", id));
        syncTaskControls();
    }

    private void applySettings() {
        PacketDistributor.sendToServer(new UpdateCargoSpawnerConfigPacket(
            this.menu.getBlockPos(),
            value(this.tradePointIdBox),
            parseSpawnOffsetX(),
            parseSpawnOffsetY(),
            parseSpawnOffsetZ()
        ));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.configMode && isDescriptionArea(mouseX, mouseY)) {
            scrollDescription(scrollY, selectedDisplayedTask());
            return true;
        }
        if (this.configMode) {
            int relX = (int) mouseX - this.leftPos - EDIT_LIST_X;
            int relY = (int) mouseY - this.topPos - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_LIST_H) {
                if (scrollY > 0) {
                    setTaskPoolScrollOffset(this.state.taskOffset() - 1);
                } else if (scrollY < 0) {
                    setTaskPoolScrollOffset(this.state.taskOffset() + 1);
                }
                return true;
            }
        } else if (this.state.displayed().size() > USE_ROWS_VISIBLE) {
            CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                this.state.useScroll().setItemCount(this.state.displayed().size());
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
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_LIST_H) {
                int row = relY / EDIT_ROW_H;
                int index = this.state.taskOffset() + row;
                if (index >= 0 && index < this.state.taskPool().size()) {
                    this.state.selectTask(index);
                    updateSelectedWeightBox();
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
                if (index >= 0 && index < this.state.displayed().size()) {
                    this.state.selectDisplayed(index);
                    updateBuyButtonState();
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
            scrollDescription(dragY > 0 ? 1.0D : -1.0D, selectedDisplayedTask());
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
            blitPanel(graphics, USE_MODEL_X, USE_SELLABLE_TYPES_Y, USE_MODEL_W, USE_SELLABLE_TYPES_H);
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
        if (this.configMode) {
            graphics.drawString(this.font, text("label.terminal_settings"), ADMIN_FIELD_X, 72, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.tradePointId"), ADMIN_FIELD_X, ADMIN_TRADE_POINT_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.spawn_offset"), ADMIN_FIELD_X, ADMIN_OFFSET_Y - 27, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.x"), ADMIN_FIELD_X, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.y"), ADMIN_FIELD_X + 104, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.z"), ADMIN_FIELD_X + 208, ADMIN_OFFSET_Y - 13, 0xFFFFFF, false);
        } else {
            this.usePanel.render(graphics, this.font, this.leftPos, this.topPos, mouseX, mouseY);
        }
    }

private boolean isDescriptionArea(double mouseX, double mouseY) {
        return this.usePanel.isDescriptionArea(mouseX, mouseY, this.leftPos, this.topPos);
    }

    private void scrollDescription(double scrollY, TaskListEntry selected) {
        this.usePanel.scrollDescription(this.font, scrollY);
    }

private void blitPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + x, this.topPos + y, width, height);
    }

private void updateModeVisibility() {
        boolean showConfig = this.configMode && canEdit();
        if (this.modeButton != null) {
            this.modeButton.visible = canEdit() && !showConfig;
            this.modeButton.setMessage(showConfig ? tr("button.buy") : tr("button.config"));
        }

        this.addTaskBox.visible = false;
        this.displayCountBox.visible = false;
        this.selectedWeightBox.visible = false;
        this.spawnOffsetXBox.visible = showConfig;
        this.spawnOffsetYBox.visible = showConfig;
        this.spawnOffsetZBox.visible = showConfig;
        this.tradePointIdBox.visible = showConfig;
        this.addButton.visible = false;
        this.saveWeightButton.visible = false;
        this.removeButton.visible = false;
        this.exitEditButton.visible = showConfig;
        this.taskPoolSlider.visible = false;
        this.buyButton.visible = !showConfig;
        updateBuyButtonState();
    }

    private void updateSelectedWeightBox() {
        TaskListEntry selected = this.state.selectedTask();
        this.selectedWeightBox.setValue(selected == null ? "1" : String.valueOf(selected.weight()));
    }

    private void syncTaskControls() {
        updateSelectedWeightBox();
        clampTaskPoolScroll();
    }

    private void clampTaskPoolScroll() {
        this.state.setTaskOffset(this.state.taskOffset());
        this.taskPoolSlider.setMaxOffset(this.state.maxTaskOffset());
        this.taskPoolSlider.syncFromOffset(this.state.taskOffset());
    }

    private void setTaskPoolScrollOffset(int offset) {
        this.state.setTaskOffset(offset);
        this.taskPoolSlider.syncFromOffset(this.state.taskOffset());
    }

private TaskListEntry selectedDisplayedTask() {
        return this.state.selectedDisplayed();
    }

private boolean isLocked(TaskListEntry entry) {
        return CargoSpawnerPurchasePolicy.evaluate(this.menu, entry).locked();
    }

    private void updateBuyButtonState() {
        if (this.buyButton != null) {
            TaskListEntry selected = selectedDisplayedTask();
            this.buyButton.active = this.buyButton.visible && selected != null && !isLocked(selected);
        }
    }

private boolean canEdit() {
        return this.menu.isAdminMode();
    }

private String initialTradePointId() {
        return this.configAccess.tradePointId();
    }

    private int initialSpawnOffsetX() {
        return this.configAccess.offsetX();
    }

    private int initialSpawnOffsetY() {
        return this.configAccess.offsetY();
    }

    private int initialSpawnOffsetZ() {
        return this.configAccess.offsetZ();
    }

    private String initialCargoDefinitionIdsRaw() {
        return this.configAccess.cargoDefinitionIds();
    }

    private int initialDisplayCount() {
        return this.configAccess.displayCount();
    }

    private String initialWeightsRaw() {
        return this.configAccess.weights();
    }

    private int parseSpawnOffsetX() {
        return this.configAccess.parseOffset(this.spawnOffsetXBox, initialSpawnOffsetX());
    }

    private int parseSpawnOffsetY() {
        return this.configAccess.parseOffset(this.spawnOffsetYBox, initialSpawnOffsetY());
    }

    private int parseSpawnOffsetZ() {
        return this.configAccess.parseOffset(this.spawnOffsetZBox, initialSpawnOffsetZ());
    }

private static String value(EditBox box) {
        return box == null ? "" : value(box.getValue());
    }

    private static String value(String raw) {
        return raw == null ? "" : raw.trim();
    }

private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

}

