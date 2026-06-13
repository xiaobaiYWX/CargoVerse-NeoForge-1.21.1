package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.network.TriggerCargoSpawnerPurchasePacket;
import cn.or15.vstrade.network.UpdateCargoSpawnerConfigPacket;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoSpawnerScreen extends AbstractContainerScreen<CargoSpawnerMenu> {
    private static final int BG_WIDTH = 286;
    private static final int BG_HEIGHT = 300;
    private static final String LANG = "screen.vs_trade.cargo_spawner.";
    private static final ResourceLocation PANEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/cargo_spawner_panel.png");
    private static final ResourceLocation INSET_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/cargo_spawner_inset.png");

    private static final int RIGHT_COL_X = 208;
    private static final int RIGHT_COL_W = 64;
    private static final int MODE_BUTTON_Y = 8;
    private static final int ADD_BUTTON_Y = 48;
    private static final int DISPLAY_LABEL_Y = 84;
    private static final int DISPLAY_BOX_Y = 96;
    private static final int WEIGHT_LABEL_Y = 124;
    private static final int WEIGHT_BOX_Y = 136;
    private static final int SAVE_BUTTON_Y = 164;
    private static final int REMOVE_BUTTON_Y = 188;
    private static final int CLEAR_BUTTON_Y = 212;
    private static final int APPLY_BUTTON_Y = 268;
    private static final int BUY_BUTTON_Y = 160;

    private static final int USE_LIST_X = 14;
    private static final int USE_LIST_Y = 32;
    private static final int USE_LIST_W = 176;
    private static final int USE_ROW_H = 28;
    private static final int USE_ROWS_VISIBLE = 5;

    private static final int EDIT_LIST_X = 14;
    private static final int EDIT_LIST_Y = 120;
    private static final int EDIT_LIST_W = 180;
    private static final int EDIT_ROW_H = 20;
    private static final int EDIT_ROWS_VISIBLE = 4;

    private boolean configMode;

    private EditBox sellTypeMultipliersBox;
    private EditBox marketIdBox;
    private EditBox spawnOffsetXBox;
    private EditBox spawnOffsetYBox;
    private EditBox spawnOffsetZBox;
    private EditBox addTaskBox;
    private EditBox displayCountBox;
    private EditBox selectedWeightBox;

    private Button modeButton;
    private Button buyButton;
    private Button applyButton;
    private Button addButton;
    private Button saveWeightButton;
    private Button removeButton;
    private Button clearButton;

    private ScrollSlider taskPoolSlider;

    private List<TaskListEntry> displayedTasks = List.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;

    private final List<Long> editTaskIds = new ArrayList<>();
    private final Map<Long, Integer> editWeights = new LinkedHashMap<>();
    private List<TaskListEntry> taskPoolEntries = List.of();
    private int selectedTaskPoolIndex = -1;
    private int taskPoolScrollOffset = 0;

    public CargoSpawnerScreen(CargoSpawnerMenu menu, Inventory inventory, Component title) {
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

        this.sellTypeMultipliersBox = makeField(left + 14, top + 216, 180, initialSellTypeMultipliersRaw(), 512);
        this.spawnOffsetXBox = makeOffsetField(left + 14, top + 240, initialSpawnOffsetX());
        this.spawnOffsetYBox = makeOffsetField(left + 76, top + 240, initialSpawnOffsetY());
        this.spawnOffsetZBox = makeOffsetField(left + 138, top + 240, initialSpawnOffsetZ());
        this.marketIdBox = makeField(left + 14, top + 268, 180, initialMarketId(), 64);
        this.addTaskBox = makeField(left + 14, top + 32, 180, "", 2048);

        this.displayCountBox = makeField(left + RIGHT_COL_X, top + DISPLAY_BOX_Y, 56, String.valueOf(initialDisplayCount()), 2);
        this.displayCountBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,2}"));

        this.selectedWeightBox = makeField(left + RIGHT_COL_X, top + WEIGHT_BOX_Y, 56, "1", 4);
        this.selectedWeightBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}"));

        this.modeButton = this.addRenderableWidget(Button.builder(tr("button.config"), button -> toggleMode())
            .pos(left + RIGHT_COL_X, top + MODE_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.buyButton = this.addRenderableWidget(Button.builder(tr("button.buy"), button -> purchaseSelectedTask())
            .pos(left + RIGHT_COL_X, top + BUY_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.applyButton = this.addRenderableWidget(Button.builder(tr("button.apply"), button -> applySettings())
            .pos(left + RIGHT_COL_X, top + APPLY_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add"), button -> addTasks())
            .pos(left + RIGHT_COL_X, top + ADD_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.saveWeightButton = this.addRenderableWidget(Button.builder(tr("button.save_weight"), button -> saveSelectedWeight())
            .pos(left + RIGHT_COL_X, top + SAVE_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove"), button -> removeSelectedTask())
            .pos(left + RIGHT_COL_X, top + REMOVE_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.clearButton = this.addRenderableWidget(Button.builder(tr("button.clear"), button -> clearSettings())
            .pos(left + RIGHT_COL_X, top + CLEAR_BUTTON_Y).size(RIGHT_COL_W, 20).build());

        this.taskPoolSlider = this.addRenderableWidget(new ScrollSlider(left + 196, top + 120, 12, EDIT_ROW_H * EDIT_ROWS_VISIBLE, this::setTaskPoolScrollOffset));

        loadEditStateFromBlockEntity();
        rebuildDisplayedTasks();
        updateModeVisibility();
    }

    private EditBox makeField(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, 18, Component.empty());
        box.setValue(value);
        box.setMaxLength(maxLength);
        this.addRenderableWidget(box);
        return box;
    }

    private EditBox makeOffsetField(int x, int y, int value) {
        EditBox box = makeField(x, y, 54, String.valueOf(value), 4);
        box.setFilter(text -> text.isEmpty() || text.matches("-?\\d{0,3}"));
        return box;
    }

    private void loadEditStateFromBlockEntity() {
        this.editTaskIds.clear();
        this.editWeights.clear();
        this.editTaskIds.addAll(TaskPanelTaskResolver.parseTaskIds(initialTaskIdsRaw()));
        this.editWeights.putAll(TaskPanelTaskResolver.parseWeights(initialWeightsRaw()));
        this.displayCountBox.setValue(String.valueOf(initialDisplayCount()));
        rebuildTaskPoolEntries();
    }

    private void rebuildDisplayedTasks() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (Long taskId : TaskPanelTaskResolver.parseTaskIds(this.menu.getTaskIdsRaw())) {
            Task task = TaskPanelTaskResolver.resolveClientTask(taskId);
            if (task == null) {
                entries.add(new TaskListEntry(taskId, text("missing_cargo_definition", taskId), "", Icon.empty(), 1));
                continue;
            }
            String subtitle = this.menu.getSalePreviewSubtitle(taskId);
            if (subtitle == null || subtitle.isBlank()) {
                subtitle = TaskPanelTaskResolver.subtitleForTask(task);
            }
            entries.add(new TaskListEntry(taskId, task.getTitle().getString(), subtitle, task.getIcon(), 1));
        }
        this.displayedTasks = entries;
        this.selectedIndex = entries.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, entries.size() - 1);
        this.scrollOffset = 0;
    }

    private void rebuildTaskPoolEntries() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (Long taskId : this.editTaskIds) {
            Task task = TaskPanelTaskResolver.resolveClientTask(taskId);
            int weight = Math.max(1, this.editWeights.getOrDefault(taskId, 1));
            if (task == null) {
                entries.add(new TaskListEntry(taskId, text("missing_cargo_definition", taskId), "", Icon.empty(), weight));
            } else {
                entries.add(new TaskListEntry(taskId, task.getTitle().getString(), "", task.getIcon(), weight));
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

    private void purchaseSelectedTask() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.displayedTasks.size()) {
            return;
        }
        PacketDistributor.sendToServer(
            new TriggerCargoSpawnerPurchasePacket(this.menu.getBlockPos(), this.displayedTasks.get(this.selectedIndex).taskId())
        );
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
                this.editWeights.putIfAbsent(taskId, 1);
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

        long taskId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).taskId();
        this.editWeights.put(taskId, weight);
        rebuildTaskPoolEntries();
    }

    private void removeSelectedTask() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return;
        }

        long taskId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).taskId();
        this.editTaskIds.remove(taskId);
        this.editWeights.remove(taskId);
        if (this.selectedTaskPoolIndex >= this.editTaskIds.size()) {
            this.selectedTaskPoolIndex = this.editTaskIds.size() - 1;
        }
        rebuildTaskPoolEntries();
    }

    private void clearSettings() {
        this.addTaskBox.setValue("");
        this.selectedWeightBox.setValue("1");
        this.displayCountBox.setValue("3");
        this.editTaskIds.clear();
        this.editWeights.clear();
        this.selectedTaskPoolIndex = -1;
        this.taskPoolScrollOffset = 0;
        rebuildTaskPoolEntries();
    }

    private void applySettings() {
        int displayCount = parseDisplayCount();
        this.displayCountBox.setValue(String.valueOf(displayCount));
        PacketDistributor.sendToServer(new UpdateCargoSpawnerConfigPacket(
            this.menu.getBlockPos(),
            value(this.sellTypeMultipliersBox),
            value(this.marketIdBox),
            TaskPanelTaskResolver.serializeTaskIds(this.editTaskIds),
            displayCount,
            TaskPanelTaskResolver.serializeWeights(this.editWeights),
            parseSpawnOffsetX(),
            parseSpawnOffsetY(),
            parseSpawnOffsetZ()
        ));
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
        } else if (this.displayedTasks.size() > USE_ROWS_VISIBLE) {
            int relX = (int) mouseX - this.leftPos - USE_LIST_X;
            int relY = (int) mouseY - this.topPos - USE_LIST_Y;
            if (relX >= 0 && relX < USE_LIST_W && relY >= 0 && relY < USE_ROW_H * USE_ROWS_VISIBLE) {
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
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                int row = relY / EDIT_ROW_H;
                int index = this.taskPoolScrollOffset + row;
                if (index >= 0 && index < this.taskPoolEntries.size()) {
                    this.selectedTaskPoolIndex = index;
                    updateSelectedWeightBox();
                    return true;
                }
            }
        } else {
            int relX = (int) mouseX - this.leftPos - USE_LIST_X;
            int relY = (int) mouseY - this.topPos - USE_LIST_Y;
            if (relX >= 0 && relX < USE_LIST_W && relY >= 0 && relY < USE_ROW_H * USE_ROWS_VISIBLE) {
                int row = relY / USE_ROW_H;
                int index = this.scrollOffset + row;
                if (index >= 0 && index < this.displayedTasks.size()) {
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
        if (this.configMode) {
            graphics.drawString(this.font, text("label.add_cargo_definition"), 14, 20, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.display_count"), RIGHT_COL_X, DISPLAY_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.weight"), RIGHT_COL_X, WEIGHT_LABEL_Y, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.pool"), 14, 108, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.cargo_definition_hint"), 14, 56, 0xA9B7C6, false);
            graphics.drawString(this.font, text("label.sell_type_multipliers"), 14, 202, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.spawn_offset"), 14, 226, 0xC8D6F0, false);
            graphics.drawString(this.font, text("axis.x"), 14, 230, 0xA9B7C6, false);
            graphics.drawString(this.font, text("axis.y"), 76, 230, 0xA9B7C6, false);
            graphics.drawString(this.font, text("axis.z"), 138, 230, 0xA9B7C6, false);
            graphics.drawString(this.font, text("label.market_id"), 14, 254, 0xC8D6F0, false);
            graphics.drawString(this.font, text("label.daily_refresh_hint"), 14, 68, 0xA9B7C6, false);
            drawTaskPool(graphics);
        } else {
            graphics.drawString(this.font, text("label.available_cargo"), 14, 20, 0xC8D6F0, false);
            drawUseTaskList(graphics);
            drawBuyFooter(graphics);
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
            graphics.drawString(this.font, trim(entry.title(), 118), x + 22, y + 3, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.weight_short", entry.weight()), x + 22, y + 12, 0xD8C58A, false);
        }
    }

    private void drawUseTaskList(GuiGraphics graphics) {
        for (int i = 0; i < USE_ROWS_VISIBLE; i++) {
            int index = this.scrollOffset + i;
            int x = USE_LIST_X;
            int y = USE_LIST_Y + i * USE_ROW_H;
            boolean selected = index == this.selectedIndex;
            int bg = selected ? 0xFF355A8A : 0xFF202020;
            graphics.fill(x, y, x + USE_LIST_W, y + USE_ROW_H - 2, bg);

            if (index >= this.displayedTasks.size()) {
                continue;
            }

            TaskListEntry entry = this.displayedTasks.get(index);
            if (!entry.icon().isEmpty()) {
                entry.icon().draw(graphics, x + 2, y + 2, 16, 16);
            }
            graphics.drawString(this.font, trim(entry.title(), USE_LIST_W - 28), x + 24, y + 4, 0xFFFFFF, false);
            if (!entry.subtitle().isBlank()) {
                graphics.drawString(this.font, trim(entry.subtitle(), USE_LIST_W - 28), x + 24, y + 15, 0xA9B7C6, false);
            }
        }
    }

    private void drawBuyFooter(GuiGraphics graphics) {
        CargoSpawnerBlockEntity spawner = getSpawner();
        if (spawner != null) {
            graphics.drawString(this.font, trim(text("footer.position", spawner.pointKey()), 176), 14, 178, 0xC8D6F0, false);
            graphics.drawString(this.font, trim(text("footer.sell_type_multipliers", safeString(spawner.getSellTypeMultipliersRaw())), 176), 14, 190, 0xA9B7C6, false);
            graphics.drawString(this.font, trim(text("footer.last_result", safeString(spawner.getLastResult())), 176), 14, 202, 0xE3D58C, false);
        }
    }

    private void updateModeVisibility() {
        boolean showConfig = this.configMode && canEdit();
        if (this.modeButton != null) {
            this.modeButton.visible = canEdit();
            this.modeButton.setMessage(showConfig ? tr("button.buy") : tr("button.config"));
        }

        this.addTaskBox.visible = showConfig;
        this.displayCountBox.visible = showConfig;
        this.selectedWeightBox.visible = showConfig;
        this.sellTypeMultipliersBox.visible = showConfig;
        this.spawnOffsetXBox.visible = showConfig;
        this.spawnOffsetYBox.visible = showConfig;
        this.spawnOffsetZBox.visible = showConfig;
        this.marketIdBox.visible = showConfig;
        this.addButton.visible = showConfig;
        this.saveWeightButton.visible = showConfig;
        this.removeButton.visible = showConfig;
        this.clearButton.visible = showConfig;
        this.applyButton.visible = showConfig;
        this.taskPoolSlider.visible = showConfig && this.taskPoolEntries.size() > EDIT_ROWS_VISIBLE;
        this.buyButton.visible = !showConfig;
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

    private boolean canEdit() {
        return this.minecraft != null && this.minecraft.player != null && this.minecraft.player.getAbilities().instabuild;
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

    private String initialSellTypeMultipliersRaw() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getSellTypeMultipliersRaw()) : safeString(this.menu.getSellTypeMultipliersRaw());
    }

    private String initialMarketId() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getMarketId()) : safeString(this.menu.getMarketId());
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

    private String initialTaskIdsRaw() {
        CargoSpawnerBlockEntity spawner = getSpawner();
        return spawner != null ? safeString(spawner.getTaskIdsRaw()) : "";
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

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

    private record TaskListEntry(long taskId, String title, String subtitle, Icon icon, int weight) {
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

