package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoInstanceSnapshot;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.currency.CurrencyService;
import cn.or15.vstrade.client.CargoDescriptionText;
import cn.or15.vstrade.client.preview.CargoStructurePreview;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.network.TriggerCargoSpawnerPurchasePacket;
import cn.or15.vstrade.network.UpdateCargoSpawnerConfigPacket;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoSpawnerScreen extends AbstractContainerScreen<CargoSpawnerMenu> {
    private static final int BG_WIDTH = 620;
    private static final int BG_HEIGHT = 340;
    private static final String LANG = "screen.cargoverse.buy_terminal.";
    private static final float CARGO_PREVIEW_SCALE_MULTIPLIER = 1.2F;
    private static final int CARGO_PREVIEW_Y_OFFSET = -20;
    private static final ResourceLocation CARGO_STOCK_ICON = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/cargo_stock/cargo_icon.png");
    private static final ResourceLocation SOLD_OUT_OVERLAY = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/buy_terminal/sold_out.png");
    private static final int CARGO_STOCK_ICON_SOURCE_SIZE = 209;
    private static final int CARGO_STOCK_ICON_SIZE = 25;
    private static final int CARGO_STOCK_ICON_STEP_X = 25;
    private static final int CARGO_STOCK_ICON_STEP_Y = 23;
    private static final int CARGO_STOCK_ICON_COLUMNS = 5;
    private static final int CARGO_STOCK_ICON_ROWS = 3;
    private static final int CARGO_STOCK_ICON_MAX = CARGO_STOCK_ICON_COLUMNS * CARGO_STOCK_ICON_ROWS;

    private static final int ADD_BUTTON_Y = 255;
    private static final int DISPLAY_LABEL_Y = 303;
    private static final int DISPLAY_BOX_Y = 317;
    private static final int WEIGHT_LABEL_Y = 272;
    private static final int WEIGHT_BOX_Y = 286;
    private static final int SAVE_BUTTON_Y = 284;
    private static final int REMOVE_BUTTON_Y = 255;
    private static final int USE_DETAIL_X = 18;
    private static final int USE_DETAIL_Y = 35;
    private static final int USE_DETAIL_W = 146;
    private static final int USE_DETAIL_H = 233;
    private static final int USE_MODEL_X = 171;
    private static final int USE_MODEL_Y = 35;
    private static final int USE_MODEL_W = 278;
    private static final int USE_MODEL_H = 220;
    private static final int USE_SELLABLE_TYPES_Y = 261;
    private static final int USE_SELLABLE_TYPES_H = 54;
    private static final int USE_LIST_X = 456;
    private static final int USE_LIST_Y = 35;
    private static final int USE_LIST_W = 146;
    private static final int USE_LIST_H = 281;
    private static final int USE_ROW_H = 38;
    private static final int USE_ROWS_VISIBLE = 7;
    private static final int USE_BUY_BUTTON_X = 18;
    private static final int USE_BUY_BUTTON_Y = 272;
    private static final int USE_CONFIG_BUTTON_X = 93;
    private static final int USE_CONFIG_BUTTON_Y = 295;

    private static final int MODEL_X = 18;
    private static final int MODEL_Y = 30;
    private static final int MODEL_W = 292;
    private static final int MODEL_H = 220;
    private static final int INFO_X = 315;
    private static final int INFO_Y = MODEL_Y;
    private static final int INFO_W = 125;
    private static final int INFO_H = 220;
    private static final int EDIT_LIST_X = 446;
    private static final int EDIT_LIST_Y = MODEL_Y;
    private static final int EDIT_LIST_W = 152;
    private static final int EDIT_LIST_H = 192;
    private static final int EDIT_ROW_H = 22;
    private static final int EDIT_ROWS_VISIBLE = 8;
    private static final int OFFSET_Y = 263;
    private static final int TRADE_POINT_ID_X = 371;
    private static final int TRADE_POINT_ID_Y = 299;
    private static final int ADMIN_PANEL_X = 128;
    private static final int ADMIN_PANEL_Y = 58;
    private static final int ADMIN_PANEL_W = 364;
    private static final int ADMIN_PANEL_H = 246;
    private static final int ADMIN_FIELD_X = 158;
    private static final int ADMIN_FIELD_W = 304;
    private static final int ADMIN_DEFINITION_Y = 102;
    private static final int ADMIN_TRADE_POINT_Y = 154;
    private static final int ADMIN_OFFSET_Y = 218;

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

    private ScrollSlider taskPoolSlider;

    private List<TaskListEntry> displayedTasks = List.of();
    private Map<String, Integer> syncedRemainingStocks = Map.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private int descriptionScrollOffset = 0;
    private Component hoveredAffixTooltip;
    private Component hoveredCargoTypeTooltip;

    private final List<String> editCargoDefinitionIds = new ArrayList<>();
    private final Map<String, Integer> editWeights = new LinkedHashMap<>();
    private List<TaskListEntry> taskPoolEntries = List.of();
    private int selectedTaskPoolIndex = -1;
    private int taskPoolScrollOffset = 0;

    public CargoSpawnerScreen(CargoSpawnerMenu menu, Inventory inventory, Component title) {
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

        this.taskPoolSlider = this.addRenderableWidget(new ScrollSlider(left + EDIT_LIST_X + EDIT_LIST_W + 2, top + EDIT_LIST_Y, 10, EDIT_LIST_H, this::setTaskPoolScrollOffset));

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
        this.editCargoDefinitionIds.clear();
        this.editWeights.clear();
        this.editCargoDefinitionIds.addAll(CargoDefinitionSelection.parseCargoDefinitionIds(initialCargoDefinitionIdsRaw()));
        this.editWeights.putAll(CargoDefinitionSelection.parseCargoDefinitionWeights(initialWeightsRaw()));
        this.displayCountBox.setValue(String.valueOf(initialDisplayCount()));
        rebuildTaskPoolEntries();
    }

    private void rebuildDisplayedTasks() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String saleSlotKey : this.menu.getSaleSlotKeys()) {
            String cargoDefinitionId = this.menu.getCargoDefinitionId(saleSlotKey);
            CargoInstanceSnapshot snapshot = this.menu.getCargoDisplaySnapshot(saleSlotKey);
            if (snapshot.isEmpty()) {
                entries.add(new TaskListEntry(saleSlotKey, cargoDefinitionId, text("missing_cargo_definition", cargoDefinitionId), CargoPricePreview.EMPTY, 1, 0));
                continue;
            }
            entries.add(new TaskListEntry(saleSlotKey, cargoDefinitionId, snapshot.displayName(), this.menu.getSalePreview(saleSlotKey), 1, remainingStock(saleSlotKey)));
        }
        this.displayedTasks = entries;
        this.selectedIndex = entries.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, entries.size() - 1);
        this.scrollOffset = 0;
    }

    private void rebuildTaskPoolEntries() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String cargoDefinitionId : this.editCargoDefinitionIds) {
            CargoInstanceSnapshot snapshot = this.menu.getCargoDisplaySnapshot(cargoDefinitionId);
            int weight = Math.max(1, this.editWeights.getOrDefault(cargoDefinitionId, 1));
            if (snapshot.isEmpty()) {
                entries.add(new TaskListEntry(cargoDefinitionId, cargoDefinitionId, text("missing_cargo_definition", cargoDefinitionId), CargoPricePreview.EMPTY, weight, 0));
            } else {
                entries.add(new TaskListEntry(cargoDefinitionId, cargoDefinitionId, snapshot.displayName(), CargoPricePreview.EMPTY, weight, 0));
            }
        }
        this.taskPoolEntries = entries;
        if (entries.isEmpty()) {
            this.selectedTaskPoolIndex = -1;
            this.selectedWeightBox.setValue("1");
        } else {
            this.selectedTaskPoolIndex = Mth.clamp(this.selectedTaskPoolIndex, 0, entries.size() - 1);
            updateSelectedWeightBox();
        }
        clampTaskPoolScroll();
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
        if (this.selectedIndex < 0 || this.selectedIndex >= this.displayedTasks.size()) {
            return;
        }
        if (isLocked(this.displayedTasks.get(this.selectedIndex))) {
            return;
        }
        PacketDistributor.sendToServer(
            new TriggerCargoSpawnerPurchasePacket(this.menu.getBlockPos(), this.displayedTasks.get(this.selectedIndex).saleSlotKey())
        );
    }

    public static void handleStockUpdate(BlockPos pos, Map<String, Integer> remainingStocks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CargoSpawnerScreen screen && screen.menu.getBlockPos().equals(pos)) {
            screen.applyStockUpdate(remainingStocks);
        }
    }

    private void applyStockUpdate(Map<String, Integer> remainingStocks) {
        this.syncedRemainingStocks = remainingStocks == null ? Map.of() : new LinkedHashMap<>(remainingStocks);
        List<TaskListEntry> updated = new ArrayList<>();
        for (TaskListEntry entry : this.displayedTasks) {
            updated.add(entry.withRemainingStock(remainingStock(entry.saleSlotKey())));
        }
        this.displayedTasks = updated;
        this.selectedIndex = updated.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, updated.size() - 1);
        updateBuyButtonState();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateBuyButtonState();
    }

    private int remainingStock(String cargoDefinitionId) {
        if (this.syncedRemainingStocks.containsKey(cargoDefinitionId)) {
            return Math.max(-1, this.syncedRemainingStocks.get(cargoDefinitionId));
        }
        return this.menu.getRemainingStock(cargoDefinitionId);
    }

    private void addTasks() {
        List<String> incoming = CargoDefinitionSelection.parseCargoDefinitionIds(value(this.addTaskBox));
        if (incoming.isEmpty()) {
            return;
        }

        boolean changed = false;
        for (String cargoDefinitionId : incoming) {
            if (!this.editCargoDefinitionIds.contains(cargoDefinitionId)) {
                this.editCargoDefinitionIds.add(cargoDefinitionId);
                this.editWeights.putIfAbsent(cargoDefinitionId, 1);
                changed = true;
            }
        }

        if (changed) {
            rebuildTaskPoolEntries();
        }
        this.addTaskBox.setValue("");
    }

    private void saveSelectedWeight() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return;
        }

        int weight;
        try {
            weight = Math.max(1, Integer.parseInt(value(this.selectedWeightBox)));
        } catch (NumberFormatException ignored) {
            weight = 1;
        }

        String cargoDefinitionId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).cargoDefinitionId();
        this.editWeights.put(cargoDefinitionId, weight);
        rebuildTaskPoolEntries();
    }

    private void removeSelectedTask() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return;
        }

        String cargoDefinitionId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).cargoDefinitionId();
        this.editCargoDefinitionIds.remove(cargoDefinitionId);
        this.editWeights.remove(cargoDefinitionId);
        if (this.selectedTaskPoolIndex >= this.editCargoDefinitionIds.size()) {
            this.selectedTaskPoolIndex = this.editCargoDefinitionIds.size() - 1;
        }
        rebuildTaskPoolEntries();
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
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset - 1);
                } else if (scrollY < 0) {
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset + 1);
                }
                return true;
            }
        } else if (this.displayedTasks.size() > USE_ROWS_VISIBLE) {
            Rect list = fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                int maxOffset = Math.max(0, this.displayedTasks.size() - USE_ROWS_VISIBLE);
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
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_LIST_H) {
                int row = relY / EDIT_ROW_H;
                int index = this.taskPoolScrollOffset + row;
                if (index >= 0 && index < this.taskPoolEntries.size()) {
                    this.selectedTaskPoolIndex = index;
                    updateSelectedWeightBox();
                    return true;
                }
            }
        } else {
            Rect list = fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                int row = relY / USE_ROW_H;
                int index = this.scrollOffset + row;
                if (index >= 0 && index < this.displayedTasks.size()) {
                    this.selectedIndex = index;
                    this.descriptionScrollOffset = 0;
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
        this.hoveredAffixTooltip = null;
        this.hoveredCargoTypeTooltip = null;
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        if (this.hoveredAffixTooltip != null) {
            graphics.renderTooltip(this.font, this.hoveredAffixTooltip, mouseX, mouseY);
        } else if (this.hoveredCargoTypeTooltip != null) {
            graphics.renderTooltip(this.font, this.hoveredCargoTypeTooltip, mouseX, mouseY);
        }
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
            graphics.drawString(this.font, text("label.details"), USE_DETAIL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.cargo_model"), USE_MODEL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.available_cargo"), USE_LIST_X, 20, 0xFFFFFF, false);
            drawUseCargoDetails(graphics, mouseX, mouseY);
            drawUseCargoModel(graphics);
            drawSellableCargoTypes(graphics, mouseX, mouseY);
            drawUseTaskList(graphics, mouseX, mouseY);
        }
    }

    private void drawTaskPool(GuiGraphics graphics) {
        for (int i = 0; i < EDIT_ROWS_VISIBLE; i++) {
            int index = this.taskPoolScrollOffset + i;
            int x = EDIT_LIST_X;
            int y = EDIT_LIST_Y + i * EDIT_ROW_H;
            boolean selected = index == this.selectedTaskPoolIndex;
            int bg = selected ? 0xFF355A8A : 0x00000000;
            if (selected) {
                graphics.fill(x, y, x + EDIT_LIST_W, y + EDIT_ROW_H - 2, bg);
            }

            if (index >= this.taskPoolEntries.size()) {
                continue;
            }

            TaskListEntry entry = this.taskPoolEntries.get(index);
            int primary = selected ? 0xFFFFFF : 0x202020;
            int secondary = selected ? 0xE6D38B : 0x5A4A13;
            graphics.drawString(this.font, trim(entry.title(), 118), x + 22, y + 3, primary, false);
            graphics.drawString(this.font, text("label.weight_short", entry.weight()), x + 22, y + 12, secondary, false);
        }
    }

    private void drawCargoModel(GuiGraphics graphics) {
        Rect model = contentArea(MODEL_X, MODEL_Y, MODEL_W, MODEL_H, 5, 5);
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), model.x(), model.y() + model.height() / 2, 0xA9B7C6, false);
            return;
        }
        int titleY = model.y() + model.height() - 12;
        int previewHeight = Math.max(80, titleY - model.y() - 4);
        int previewY = model.y() + CARGO_PREVIEW_Y_OFFSET;
        CargoStructurePreview.draw(graphics, this.font, this.menu.getStructurePreview(selected.cargoDefinitionId()), model.x(), previewY, model.width(), previewHeight, 0xA9B7C6, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, this.leftPos + model.x(), this.topPos + previewY);
        graphics.drawString(this.font, trim(selected.title(), model.width()), model.x(), titleY, 0xFFFFFF, false);
    }

    private void drawCargoInfo(GuiGraphics graphics) {
        int y = INFO_Y + 8;
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), INFO_X + 6, y, 0x444444, false);
            return;
        }

        CargoInstanceSnapshot snapshot = cargoSnapshotFor(selected);
        if (snapshot.isEmpty()) {
            graphics.drawString(this.font, trim(text("missing_cargo_definition", selected.cargoDefinitionId()), INFO_W - 12), INFO_X + 6, y, 0xAA2222, false);
            return;
        }

        CargoDisplayInfo info = displayInfoFor(selected);
        List<InfoLine> lines = List.of(
            new InfoLine(text("info.id", info.cargoDefinitionId()), 0x5B421F),
            new InfoLine(text("info.name", info.title()), 0x8A5A12),
            new InfoLine(text("info.template", snapshot.templateId()), 0x4A6173),
            new InfoLine(text("info.type", cargoTypeName(info.cargoType())), 0x356B82),
            new InfoLine(text("info.level", info.cargoLevel()), 0x356B82),
            new InfoLine(text("info.weight", CargoMassFormatter.format(info.mass())), 0x356B82),
            new InfoLine(text("info.base_buy_price", info.baseBuyPrice()), 0x8A6812),
            new InfoLine(text("info.base_sell_price", info.baseSellPrice()), 0x8A6812),
            new InfoLine(text("info.currency", info.definitionCurrencyText()), 0x27734A),
            new InfoLine(text("info.max_owned", info.maxOwned()), 0x356B82),
            new InfoLine(text("info.affixes", info.affixIds().size()), 0x72458F)
        );
        for (InfoLine line : lines) {
            graphics.drawString(this.font, trim(line.text(), INFO_W - 12), INFO_X + 6, y, line.color(), false);
            y += 12;
            if (y > INFO_Y + INFO_H - 12) {
                break;
            }
        }
    }

    private void drawUseTaskList(GuiGraphics graphics, int mouseX, int mouseY) {
        Rect list = fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
        int textPad = 6;
        int rows = Math.max(1, Math.min(USE_ROWS_VISIBLE, list.height() / USE_ROW_H));
        for (int i = 0; i < rows; i++) {
            int index = this.scrollOffset + i;
            int x = list.x();
            int y = list.y() + i * USE_ROW_H;
            boolean selected = index == this.selectedIndex;
            if (selected) {
                graphics.fill(x, y, x + list.width(), y + USE_ROW_H - 2, 0xFF355A8A);
            }

            if (index >= this.displayedTasks.size()) {
                continue;
            }

            TaskListEntry entry = this.displayedTasks.get(index);
            LockState lock = lockState(entry);
            int textWidth = list.width() - textPad * 2 - 28;
            int primary = lock.locked() ? 0xFF999999 : 0xFFF2F2F2;
            int price = lock.insufficientFunds() ? 0xFFE06D6D : lock.locked() ? 0xFF858585 : selected ? 0xFFFFE08A : 0xFFD8B85C;
            int reason = 0xFF8A8A8A;
            graphics.drawString(this.font, trim(entry.title(), textWidth), x + textPad, y + 3, primary, false);
            graphics.drawString(this.font, trim(useListSummary(entry), textWidth), x + textPad, y + 14, price, false);
            if (!lock.reason().isBlank()) {
                graphics.drawString(this.font, trim(lock.reason(), textWidth), x + textPad, y + 25, reason, false);
            }

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, lock.locked() ? 0.42F : 1.0F);
            Component hovered = CargoTypeIconRenderer.render(
                graphics,
                List.of(this.menu.getCargoType(entry.saleSlotKey())),
                x + list.width() - 25,
                y + 9,
                21,
                mouseX - this.leftPos,
                mouseY - this.topPos
            );
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (hovered != null) this.hoveredCargoTypeTooltip = hovered;
            if (lock.soldOut()) {
                graphics.blit(SOLD_OUT_OVERLAY, x + (list.width() - 48) / 2, y + 10, 0.0F, 0.0F, 48, 16, 48, 16);
            }
        }
    }

    private void drawUseCargoModel(GuiGraphics graphics) {
        Rect model = contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        TaskListEntry selected = selectedDisplayedTask();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), model.x(), model.y() + model.height() / 2, 0xD0D0D0, false);
            return;
        }

        int infoY = model.y() + model.height() - 80;
        int previewHeight = Math.max(90, infoY - model.y() - 8) + 15;
        int previewY = model.y() + CARGO_PREVIEW_Y_OFFSET;
        CargoStructurePreview.draw(graphics, this.font, this.menu.getStructurePreview(selected.saleSlotKey()), model.x(), previewY, model.width(), previewHeight, 0xD0D0D0, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, this.leftPos + model.x(), this.topPos + previewY);
        drawDescriptionPanel(graphics, model, infoY, cargoSnapshotFor(selected).cargoDescription());
    }

    private void drawDescriptionPanel(GuiGraphics graphics, Rect model, int infoY, String description) {
        List<FormattedCharSequence> lines = CargoDescriptionText.split(this.font, description, model.width() - 8);
        int visible = 7;
        this.descriptionScrollOffset = Mth.clamp(this.descriptionScrollOffset, 0, Math.max(0, lines.size() - visible));
        for (int i = 0; i < visible && this.descriptionScrollOffset + i < lines.size(); i++) {
            graphics.drawString(this.font, lines.get(this.descriptionScrollOffset + i), model.x(), infoY + i * 11, 0xD8B85C, false);
        }
        if (lines.size() > visible) graphics.drawString(this.font, "↕", model.x() + model.width() - 7, infoY, 0xA9B7C6, false);
    }

    private boolean isDescriptionArea(double mouseX, double mouseY) {
        int x = (int) mouseX - this.leftPos;
        int y = (int) mouseY - this.topPos;
        return x >= USE_MODEL_X && x < USE_MODEL_X + USE_MODEL_W && y >= USE_MODEL_Y + USE_MODEL_H - 85 && y < USE_MODEL_Y + USE_MODEL_H;
    }

    private void scrollDescription(double scrollY, TaskListEntry selected) {
        if (selected == null) return;
        String description = cargoSnapshotFor(selected).cargoDescription();
        int count = CargoDescriptionText.split(this.font, description, USE_MODEL_W - 18).size();
        this.descriptionScrollOffset = Mth.clamp(this.descriptionScrollOffset + (scrollY < 0 ? 1 : -1), 0, Math.max(0, count - 7));
    }

    private void drawSellableCargoTypes(GuiGraphics graphics, int mouseX, int mouseY) {
        Rect panel = contentArea(USE_MODEL_X, USE_SELLABLE_TYPES_Y, USE_MODEL_W, USE_SELLABLE_TYPES_H, 6, 2);
        graphics.drawString(this.font, text("label.sellable_cargo_types"), panel.x(), panel.y(), 0xF2F2F2, false);
        List<String> cargoTypes = this.menu.getSellableCargoTypes();
        if (cargoTypes.isEmpty()) {
            graphics.drawString(this.font, text("detail.none"), panel.x(), panel.y() + 15, 0x888888, false);
            return;
        }
        Component hovered = CargoTypeIconRenderer.render(
            graphics,
            cargoTypes,
            panel.x(),
            panel.y() + 13,
            panel.width(),
            mouseX - this.leftPos,
            mouseY - this.topPos
        );
        if (hovered != null) this.hoveredCargoTypeTooltip = hovered;
    }

    private void drawUseCargoDetails(GuiGraphics graphics, int mouseX, int mouseY) {
        Rect detail = contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 6, 6);
        int y = detail.y();
        TaskListEntry selected = selectedDisplayedTask();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), detail.x(), y, 0xD0D0D0, false);
            drawTerminalDetails(graphics, y + 20);
            return;
        }

        CargoDisplayInfo info = displayInfoFor(selected);
        List<InfoLine> lines = new ArrayList<>();
        lines.add(new InfoLine(text("detail.name", info.title().isBlank() ? selected.title() : info.title()), 0xFFDFAF));
        int cargoTypeRowY = detail.y() + 15;
        lines.add(new InfoLine("", 0));
        lines.add(new InfoLine("", 0));
        int detailsBelowCargoTypeIndex = lines.size();
        lines.add(new InfoLine(text("detail.cargo_level", info.cargoLevel()), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.cargo_units", info.cargoUnits()), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.weight", CargoMassFormatter.format(info.mass())), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.max_owned", info.maxOwned()), 0xC7D7E5));
        if (info.hasIntegrity()) {
            lines.add(new InfoLine(text("detail.max_integrity", info.maxIntegrity()), 0x8ED081));
        }
        int affixRowY = detail.y() + lines.size() * 12;
        lines.add(new InfoLine("", 0));
        lines.add(new InfoLine("", 0));
        lines.add(new InfoLine("", 0));
        int priceSectionIndex = lines.size();
        lines.add(new InfoLine(text("detail.current_sell_price", currentSaleText(selected.pricePreview())), 0xFFD166));
        lines.add(new InfoLine(text("detail.market_delta", marketDeltaText(selected.pricePreview())), marketDeltaColor(selected.pricePreview())));
        lines.add(new InfoLine(text("detail.stock_remaining", stockRemainingText(selected.remainingStock())), 0xE7C77A));
        for (int i = 0; i < lines.size(); i++) {
            InfoLine line = lines.get(i);
            if (!line.text().isBlank()) {
                int drawY = y;
                if (i >= detailsBelowCargoTypeIndex) drawY -= 3;
                if (i >= priceSectionIndex) drawY -= 12;
                graphics.drawString(this.font, trim(line.text(), detail.width()), detail.x(), drawY, line.color(), false);
            }
            y += 12;
            if (y > detail.y() + detail.height() - 9) {
                break;
            }
        }
        String cargoTypeLabel = text("detail.cargo_type", "");
        graphics.drawString(this.font, cargoTypeLabel, detail.x(), cargoTypeRowY, 0x9ED9E8, false);
        Component cargoTypeHover = CargoTypeIconRenderer.render(
            graphics,
            List.of(info.cargoType()),
            detail.x() + this.font.width(cargoTypeLabel) + 2,
            cargoTypeRowY - 4,
            21,
            mouseX - this.leftPos,
            mouseY - this.topPos
        );
        if (cargoTypeHover != null) this.hoveredCargoTypeTooltip = cargoTypeHover;
        this.hoveredAffixTooltip = CargoAffixIconRenderer.render(
            graphics,
            this.font,
            text("detail.affixes", ""),
            text("detail.none"),
            info.affixIds(),
            info.affixNameKeys(),
            detail.x(),
            affixRowY - 3,
            mouseX - this.leftPos,
            mouseY - this.topPos,
            0xC8A8FF
        );
        int stockGridY = Math.max(y + 2, detail.y() + detail.height() - 71) - 15;
        drawStockIcons(graphics, selected.remainingStock(), detail.x() + 1, stockGridY - 6);
    }

    private void drawStockIcons(GuiGraphics graphics, int remainingStock, int x, int y) {
        int filled = remainingStock < 0 ? CARGO_STOCK_ICON_MAX : Math.max(0, Math.min(CARGO_STOCK_ICON_MAX, remainingStock));
        for (int i = 0; i < CARGO_STOCK_ICON_MAX; i++) {
            boolean active = i < filled;
            if (!active) {
                RenderSystem.enableBlend();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.24F);
            }
            int col = i % CARGO_STOCK_ICON_COLUMNS;
            int row = i / CARGO_STOCK_ICON_COLUMNS;
            graphics.blit(
                CARGO_STOCK_ICON,
                x + col * CARGO_STOCK_ICON_STEP_X,
                y + row * CARGO_STOCK_ICON_STEP_Y,
                CARGO_STOCK_ICON_SIZE,
                CARGO_STOCK_ICON_SIZE,
                0.0F,
                0.0F,
                CARGO_STOCK_ICON_SOURCE_SIZE,
                CARGO_STOCK_ICON_SOURCE_SIZE,
                CARGO_STOCK_ICON_SOURCE_SIZE,
                CARGO_STOCK_ICON_SOURCE_SIZE
            );
            if (!active) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    private void drawTerminalDetails(GuiGraphics graphics, int startY) {
        Rect detail = contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 6, 6);
        int y = startY;
        List<String> lines = new ArrayList<>();
        addTerminalDetailLines(lines);
        for (String line : lines) {
            graphics.drawString(this.font, trim(line, detail.width()), detail.x(), y, 0xF2F2F2, false);
            y += 12;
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

    private void blitPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        UiSkin.drawCaroversePanel(graphics, this.leftPos + x, this.topPos + y, width, height);
    }

    private void addTerminalDetailLines(List<String> lines) {
        String tradePointId = initialTradePointId();
        lines.add(text("detail.tradePointId", tradePointId.isBlank() ? "-" : tradePointId));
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
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            this.selectedWeightBox.setValue("1");
            return;
        }
        this.selectedWeightBox.setValue(String.valueOf(this.taskPoolEntries.get(this.selectedTaskPoolIndex).weight()));
    }

    private void clampTaskPoolScroll() {
        int maxOffset = Math.max(0, this.taskPoolEntries.size() - EDIT_ROWS_VISIBLE);
        this.taskPoolScrollOffset = Mth.clamp(this.taskPoolScrollOffset, 0, maxOffset);
        this.taskPoolSlider.setMaxOffset(maxOffset);
        this.taskPoolSlider.syncFromOffset(this.taskPoolScrollOffset);
    }

    private void setTaskPoolScrollOffset(int offset) {
        int maxOffset = Math.max(0, this.taskPoolEntries.size() - EDIT_ROWS_VISIBLE);
        this.taskPoolScrollOffset = Mth.clamp(offset, 0, maxOffset);
        this.taskPoolSlider.syncFromOffset(this.taskPoolScrollOffset);
    }

    private TaskListEntry selectedTaskPoolEntry() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return null;
        }
        return this.taskPoolEntries.get(this.selectedTaskPoolIndex);
    }

    private TaskListEntry selectedDisplayedTask() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.displayedTasks.size()) {
            return null;
        }
        return this.displayedTasks.get(this.selectedIndex);
    }

    private List<String> previewLines(TaskListEntry selected) {
        CargoPricePreview safe = selected == null || selected.pricePreview() == null ? CargoPricePreview.EMPTY : selected.pricePreview();
        List<String> lines = new ArrayList<>(List.of(
            text("detail.current_sell_price", currentSaleText(safe)),
            text("detail.market_delta", marketDeltaText(safe)),
            text("detail.stock_remaining", stockRemainingText(selected == null ? 0 : selected.remainingStock()))
        ));
        return List.copyOf(lines);
    }

    private String stockRemainingText(int remainingStock) {
        return remainingStock < 0 ? text("value.infinite") : String.valueOf(Math.max(0, remainingStock));
    }

    private String useListSummary(TaskListEntry entry) {
        return currentSaleText(entry.pricePreview());
    }

    private boolean isLocked(TaskListEntry entry) {
        return lockState(entry).locked();
    }

    private LockState lockState(TaskListEntry entry) {
        if (entry == null) return new LockState(true, false, false, "");
        CargoInstanceSnapshot snapshot = cargoSnapshotFor(entry);
        int required = this.menu.getRequiredProsperity(entry.saleSlotKey());
        String reason = "";
        if (snapshot.isEmpty()) {
            reason = text("lock.invalid_definition");
        } else if (this.menu.getProsperityLevel() < required) {
            reason = text("lock.prosperity", required);
        } else if (!CargoShippingLicense.canPurchase(this.menu.getLicenseLevel(), snapshot.cargoLevel())) {
            reason = text("lock.license", snapshot.cargoLevel());
        }
        boolean soldOut = entry.remainingStock() == 0;
        boolean insufficientFunds = !snapshot.isEmpty()
            && entry.pricePreview() != null
            && entry.pricePreview().currentPrice() > 0
            && (Minecraft.getInstance().player == null
                || CurrencyService.availableValue(Minecraft.getInstance().player, snapshot.currencyId()) < entry.pricePreview().currentPrice());
        return new LockState(!reason.isBlank() || soldOut || insufficientFunds, insufficientFunds, soldOut, reason);
    }

    private void updateBuyButtonState() {
        if (this.buyButton != null) {
            TaskListEntry selected = selectedDisplayedTask();
            this.buyButton.active = this.buyButton.visible && selected != null && !isLocked(selected);
        }
    }

    private void appendWrappedLines(List<String> lines, String text, int width) {
        String remaining = safeString(text);
        if (remaining.isBlank()) {
            lines.add("");
            return;
        }
        while (!remaining.isBlank()) {
            String part = this.font.plainSubstrByWidth(remaining, width);
            if (part.isBlank()) {
                break;
            }
            lines.add(part);
            remaining = remaining.substring(part.length()).trim();
        }
    }

    private String currentSaleText(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        return priceText(safe.currencyId(), safe.currentPrice());
    }

    private String marketDeltaText(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        int delta = safe.deltaPercent();
        return delta > 0 ? "+" + delta + "%" : delta + "%";
    }

    private int marketDeltaColor(CargoPricePreview preview) {
        int delta = preview == null ? 0 : preview.deltaPercent();
        return delta > 0 ? 0xFF6B6B : delta < 0 ? 0x8ED081 : 0xE7C77A;
    }

    private String priceText(String currencyId, int price) {
        if (price <= 0) {
            return text("value.free");
        }
        String currencyName = CargoDisplayInfo.currencyName(currencyId);
        return currencyName.isBlank() ? String.valueOf(price) : currencyName + " x" + price;
    }

    private CargoInstanceSnapshot cargoSnapshotFor(TaskListEntry entry) {
        if (entry == null) return CargoInstanceSnapshot.EMPTY;
        CargoInstanceSnapshot bySlot = this.menu.getCargoDisplaySnapshot(entry.saleSlotKey());
        return bySlot.isEmpty() ? this.menu.getCargoDisplaySnapshot(entry.cargoDefinitionId()) : bySlot;
    }

    private CargoDisplayInfo displayInfoFor(TaskListEntry entry) {
        CargoInstanceSnapshot snapshot = cargoSnapshotFor(entry);
        return CargoDisplayInfo.fromSnapshot(
            -1L, entry == null ? "" : entry.cargoDefinitionId(), snapshot, "active",
            snapshot.maxIntegrity(), snapshot.maxIntegrity(), snapshot.maxIntegrity() > 0.0D ? 1.0D : -1.0D, 0L
        );
    }

    private boolean canEdit() {
        return this.menu.isAdminMode();
    }

    private int parseDisplayCount() {
        try {
            return Math.max(1, Math.min(16, Integer.parseInt(value(this.displayCountBox))));
        } catch (NumberFormatException ignored) {
            return initialDisplayCount();
        }
    }

    private CargoSpawnerBlockEntity getSpawner() {
        if (this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        BlockEntity be = this.minecraft.level.getBlockEntity(this.menu.getBlockPos());
        return be instanceof CargoSpawnerBlockEntity spawner ? spawner : null;
    }

    private String initialTradePointId() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getTradePointId()) : safeString(this.menu.getTradePointId());
    }

    private int initialSpawnOffsetX() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? spawner.getSpawnOffsetX() : this.menu.getSpawnOffsetX();
    }

    private int initialSpawnOffsetY() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? spawner.getSpawnOffsetY() : this.menu.getSpawnOffsetY();
    }

    private int initialSpawnOffsetZ() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? spawner.getSpawnOffsetZ() : this.menu.getSpawnOffsetZ();
    }

    private String initialCargoDefinitionIdsRaw() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getCargoDefinitionIdsRaw()) : "";
    }

    private int initialDisplayCount() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? spawner.getDisplayCount() : this.menu.getDisplayCount();
    }

    private String initialWeightsRaw() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getWeightsRaw()) : safeString(this.menu.getWeightsRaw());
    }

    private int parseSpawnOffsetX() {
        try {
            return Mth.clamp(Integer.parseInt(value(this.spawnOffsetXBox)), -64, 64);
        } catch (NumberFormatException ignored) {
            return initialSpawnOffsetX();
        }
    }

    private int parseSpawnOffsetY() {
        try {
            return Mth.clamp(Integer.parseInt(value(this.spawnOffsetYBox)), -64, 64);
        } catch (NumberFormatException ignored) {
            return initialSpawnOffsetY();
        }
    }

    private int parseSpawnOffsetZ() {
        try {
            return Mth.clamp(Integer.parseInt(value(this.spawnOffsetZBox)), -64, 64);
        } catch (NumberFormatException ignored) {
            return initialSpawnOffsetZ();
        }
    }

    private String trim(String text, int width) {
        return this.font.width(text) <= width ? text : this.font.plainSubstrByWidth(text, width);
    }

    private static String value(EditBox box) {
        return box == null ? "" : value(box.getValue());
    }

    private static String value(String raw) {
        return raw == null ? "" : raw.trim();
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }

    private static String cargoTypeName(String cargoType) {
        return safeString(cargoType).isBlank() ? "-" : Component.translatable(CargoType.translationKey(cargoType)).getString();
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

    private record TaskListEntry(String saleSlotKey, String cargoDefinitionId, String title, CargoPricePreview pricePreview, int weight, int remainingStock) {
        private TaskListEntry withRemainingStock(int stock) {
            return new TaskListEntry(this.saleSlotKey, this.cargoDefinitionId, this.title, this.pricePreview, this.weight, stock);
        }
    }

    private record InfoLine(String text, int color) {
    }

    private record LockState(boolean locked, boolean insufficientFunds, boolean soldOut, String reason) {
    }

    private final class ScrollSlider extends AbstractSliderButton {
        private final java.util.function.IntConsumer onChange;
        private int maxOffset;

        private ScrollSlider(int x, int y, int width, int height, java.util.function.IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), 0.0D);
            this.onChange = onChange;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.empty());
        }

        @Override
        protected void applyValue() {
            if (this.maxOffset <= 0) {
                this.onChange.accept(0);
            } else {
                this.onChange.accept((int) Math.round(this.value * this.maxOffset));
            }
        }

        private void setMaxOffset(int maxOffset) {
            this.maxOffset = Math.max(0, maxOffset);
        }

        private void syncFromOffset(int offset) {
            if (this.maxOffset <= 0) {
                this.value = 0.0D;
            } else {
                this.value = Mth.clamp((double) offset / (double) this.maxOffset, 0.0D, 1.0D);
            }
            updateMessage();
        }
    }
}


