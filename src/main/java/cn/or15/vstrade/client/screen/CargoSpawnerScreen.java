package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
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
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoSpawnerScreen extends AbstractContainerScreen<CargoSpawnerMenu> {
    private static final int BG_WIDTH = 620;
    private static final int BG_HEIGHT = 340;
    private static final String LANG = "screen.vs_trade.cargo_spawner.";
    private static final ResourceLocation PANEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/cargo_spawner_panel.png");
    private static final ResourceLocation INSET_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/cargo_spawner_inset.png");

    private static final int RIGHT_COL_X = 536;
    private static final int RIGHT_COL_W = 64;
    private static final int MODE_BUTTON_Y = 8;
    private static final int ADD_BUTTON_Y = 255;
    private static final int DISPLAY_LABEL_Y = 303;
    private static final int DISPLAY_BOX_Y = 317;
    private static final int WEIGHT_LABEL_Y = 272;
    private static final int WEIGHT_BOX_Y = 286;
    private static final int SAVE_BUTTON_Y = 284;
    private static final int REMOVE_BUTTON_Y = 255;
    private static final int CLEAR_BUTTON_Y = 212;
    private static final int APPLY_BUTTON_Y = 268;
    private static final int BUY_BUTTON_Y = 160;

    private static final int USE_LIST_X = 222;
    private static final int USE_LIST_Y = 36;
    private static final int USE_LIST_W = 176;
    private static final int USE_ROW_H = 28;
    private static final int USE_ROWS_VISIBLE = 5;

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
    private static final int PRICE_TYPE_X = 315;
    private static final int PRICE_TYPE_Y = 266;
    private static final int PRICE_MULTIPLIER_X = 315;
    private static final int PRICE_MULTIPLIER_Y = 299;
    private static final int MARKET_ID_X = 371;
    private static final int MARKET_ID_Y = 299;
    private static final int PRICE_LIST_X = 188;
    private static final int PRICE_LIST_Y = 262;
    private static final int PRICE_LIST_W = 122;
    private static final int PRICE_LIST_H = 73;
    private static final int PRICE_ROW_H = 13;
    private static final int PRICE_ROWS_VISIBLE = 5;

    private boolean configMode;

    private EditBox sellTypeMultipliersBox;
    private EditBox marketIdBox;
    private EditBox spawnOffsetXBox;
    private EditBox spawnOffsetYBox;
    private EditBox spawnOffsetZBox;
    private EditBox addTaskBox;
    private EditBox displayCountBox;
    private EditBox selectedWeightBox;
    private EditBox priceTypeBox;
    private EditBox priceMultiplierBox;

    private Button modeButton;
    private Button buyButton;
    private Button applyButton;
    private Button addButton;
    private Button saveWeightButton;
    private Button removeButton;
    private Button clearButton;
    private Button addPriceMultiplierButton;
    private Button removePriceMultiplierButton;
    private Button exitEditButton;

    private ScrollSlider taskPoolSlider;

    private List<TaskListEntry> displayedTasks = List.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;

    private final List<Long> editTaskIds = new ArrayList<>();
    private final Map<Long, Integer> editWeights = new LinkedHashMap<>();
    private List<TaskListEntry> taskPoolEntries = List.of();
    private int selectedTaskPoolIndex = -1;
    private int taskPoolScrollOffset = 0;
    private final List<PriceMultiplierEntry> priceMultiplierEntries = new ArrayList<>();
    private int selectedPriceMultiplierIndex = -1;
    private int priceMultiplierScrollOffset = 0;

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

        this.sellTypeMultipliersBox = makeField(left - 2000, top - 2000, 1, initialSellTypeMultipliersRaw(), 512);
        this.spawnOffsetXBox = makeOffsetField(left + MODEL_X, top + OFFSET_Y, initialSpawnOffsetX());
        this.spawnOffsetYBox = makeOffsetField(left + MODEL_X + 56, top + OFFSET_Y, initialSpawnOffsetY() == 0 ? 1 : initialSpawnOffsetY());
        this.spawnOffsetZBox = makeOffsetField(left + MODEL_X + 112, top + OFFSET_Y, initialSpawnOffsetZ());
        this.marketIdBox = makeField(left + MARKET_ID_X, top + MARKET_ID_Y, 50, initialMarketId(), 64);
        this.addTaskBox = makeField(left + EDIT_LIST_X + 1, top + 235, 150, "", 2048);

        this.displayCountBox = makeField(left + EDIT_LIST_X + 1, top + DISPLAY_BOX_Y, 72, String.valueOf(initialDisplayCount()), 2);
        this.displayCountBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,2}"));

        this.selectedWeightBox = makeField(left + EDIT_LIST_X + 1, top + WEIGHT_BOX_Y, 72, "1", 4);
        this.selectedWeightBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}"));
        this.priceTypeBox = makeField(left + PRICE_TYPE_X, top + PRICE_TYPE_Y, 105, "", 128);
        this.priceMultiplierBox = makeField(left + PRICE_MULTIPLIER_X, top + PRICE_MULTIPLIER_Y, 50, "1.0", 16);
        this.priceMultiplierBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}(\\.\\d{0,4})?"));

        this.modeButton = this.addRenderableWidget(Button.builder(tr("button.config"), button -> toggleMode())
            .pos(left + 375, top + 28).size(RIGHT_COL_W, 20).build());
        this.buyButton = this.addRenderableWidget(Button.builder(tr("button.buy"), button -> purchaseSelectedTask())
            .pos(left + 375, top + BUY_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.applyButton = this.addRenderableWidget(Button.builder(tr("button.apply"), button -> applySettings())
            .pos(left + RIGHT_COL_X, top + APPLY_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add_cargo"), button -> addTasks())
            .pos(left + EDIT_LIST_X + 77, top + ADD_BUTTON_Y).size(76, 18).build());
        this.saveWeightButton = this.addRenderableWidget(Button.builder(tr("button.save_weight"), button -> saveSelectedWeight())
            .pos(left + EDIT_LIST_X + 77, top + SAVE_BUTTON_Y).size(76, 20).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove_cargo"), button -> removeSelectedTask())
            .pos(left + EDIT_LIST_X, top + REMOVE_BUTTON_Y).size(75, 18).build());
        this.clearButton = this.addRenderableWidget(Button.builder(tr("button.clear"), button -> clearSettings())
            .pos(left + RIGHT_COL_X, top + CLEAR_BUTTON_Y).size(RIGHT_COL_W, 20).build());
        this.addPriceMultiplierButton = this.addRenderableWidget(Button.builder(tr("button.add_multiplier"), button -> addPriceMultiplier())
            .pos(left + 313, top + 320).size(52, 16).build());
        this.removePriceMultiplierButton = this.addRenderableWidget(Button.builder(tr("button.remove_multiplier"), button -> removeSelectedPriceMultiplier())
            .pos(left + 369, top + 320).size(56, 16).build());
        this.exitEditButton = this.addRenderableWidget(Button.builder(tr("button.exit_edit"), button -> exitEditMode())
            .pos(left + 524, top + 315).size(76, 20).build());

        this.taskPoolSlider = this.addRenderableWidget(new ScrollSlider(left + EDIT_LIST_X + EDIT_LIST_W + 2, top + EDIT_LIST_Y, 10, EDIT_LIST_H, this::setTaskPoolScrollOffset));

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
        loadPriceMultipliers(initialSellTypeMultipliersRaw());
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

    private void loadPriceMultipliers(String raw) {
        this.priceMultiplierEntries.clear();
        for (String token : safeString(raw).split("[,\\n\\r]+")) {
            String part = token.trim();
            if (part.isBlank()) {
                continue;
            }
            String[] pieces = part.split("[:=]", 2);
            if (pieces.length != 2) {
                continue;
            }
            String type = pieces[0].trim();
            String multiplier = pieces[1].trim();
            if (!type.isBlank() && !multiplier.isBlank()) {
                this.priceMultiplierEntries.add(new PriceMultiplierEntry(type, multiplier));
            }
        }
        this.selectedPriceMultiplierIndex = this.priceMultiplierEntries.isEmpty() ? -1 : 0;
        clampPriceMultiplierScroll();
        syncPriceMultiplierRawBox();
    }

    private void addPriceMultiplier() {
        String type = value(this.priceTypeBox);
        String multiplier = value(this.priceMultiplierBox);
        if (type.isBlank() || multiplier.isBlank()) {
            return;
        }
        try {
            multiplier = formatMultiplier(Math.max(0.0D, Double.parseDouble(multiplier)));
        } catch (NumberFormatException ignored) {
            return;
        }

        for (int i = 0; i < this.priceMultiplierEntries.size(); i++) {
            if (this.priceMultiplierEntries.get(i).cargoType().equals(type)) {
                this.priceMultiplierEntries.set(i, new PriceMultiplierEntry(type, multiplier));
                this.selectedPriceMultiplierIndex = i;
                syncPriceMultiplierRawBox();
                return;
            }
        }
        this.priceMultiplierEntries.add(new PriceMultiplierEntry(type, multiplier));
        this.selectedPriceMultiplierIndex = this.priceMultiplierEntries.size() - 1;
        clampPriceMultiplierScroll();
        syncPriceMultiplierRawBox();
    }

    private void removeSelectedPriceMultiplier() {
        if (this.selectedPriceMultiplierIndex < 0 || this.selectedPriceMultiplierIndex >= this.priceMultiplierEntries.size()) {
            return;
        }
        this.priceMultiplierEntries.remove(this.selectedPriceMultiplierIndex);
        if (this.selectedPriceMultiplierIndex >= this.priceMultiplierEntries.size()) {
            this.selectedPriceMultiplierIndex = this.priceMultiplierEntries.size() - 1;
        }
        clampPriceMultiplierScroll();
        syncPriceMultiplierRawBox();
    }

    private void syncPriceMultiplierRawBox() {
        this.sellTypeMultipliersBox.setValue(serializePriceMultipliers());
    }

    private String serializePriceMultipliers() {
        List<String> parts = new ArrayList<>();
        for (PriceMultiplierEntry entry : this.priceMultiplierEntries) {
            if (!entry.cargoType().isBlank() && !entry.multiplier().isBlank()) {
                parts.add(entry.cargoType() + "=" + entry.multiplier());
            }
        }
        return String.join(",", parts);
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
        syncPriceMultiplierRawBox();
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
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_LIST_H) {
                if (scrollY > 0) {
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset - 1);
                } else if (scrollY < 0) {
                    setTaskPoolScrollOffset(this.taskPoolScrollOffset + 1);
                }
                return true;
            }
            relX = (int) mouseX - this.leftPos - PRICE_LIST_X;
            relY = (int) mouseY - this.topPos - PRICE_LIST_Y;
            if (relX >= 0 && relX < PRICE_LIST_W && relY >= 0 && relY < PRICE_LIST_H) {
                if (scrollY > 0) {
                    setPriceMultiplierScrollOffset(this.priceMultiplierScrollOffset - 1);
                } else if (scrollY < 0) {
                    setPriceMultiplierScrollOffset(this.priceMultiplierScrollOffset + 1);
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
            if (relX >= 0 && relX < EDIT_LIST_W && relY >= 0 && relY < EDIT_LIST_H) {
                int row = relY / EDIT_ROW_H;
                int index = this.taskPoolScrollOffset + row;
                if (index >= 0 && index < this.taskPoolEntries.size()) {
                    this.selectedTaskPoolIndex = index;
                    updateSelectedWeightBox();
                    return true;
                }
            }
            relX = (int) mouseX - this.leftPos - PRICE_LIST_X;
            relY = (int) mouseY - this.topPos - PRICE_LIST_Y;
            if (relX >= 0 && relX < PRICE_LIST_W && relY >= 0 && relY < PRICE_LIST_H) {
                int row = relY / PRICE_ROW_H;
                int index = this.priceMultiplierScrollOffset + row;
                if (index >= 0 && index < this.priceMultiplierEntries.size()) {
                    this.selectedPriceMultiplierIndex = index;
                    PriceMultiplierEntry entry = this.priceMultiplierEntries.get(index);
                    this.priceTypeBox.setValue(entry.cargoType());
                    this.priceMultiplierBox.setValue(entry.multiplier());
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
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.configMode) {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth, this.topPos + this.imageHeight, 0xCC161616);
            graphics.fill(this.leftPos + MODEL_X, this.topPos + MODEL_Y, this.leftPos + MODEL_X + MODEL_W, this.topPos + MODEL_Y + MODEL_H, 0xFF050505);
            graphics.fill(this.leftPos + INFO_X, this.topPos + INFO_Y, this.leftPos + INFO_X + INFO_W, this.topPos + INFO_Y + INFO_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + EDIT_LIST_X, this.topPos + EDIT_LIST_Y, this.leftPos + EDIT_LIST_X + EDIT_LIST_W, this.topPos + EDIT_LIST_Y + EDIT_LIST_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + PRICE_LIST_X, this.topPos + PRICE_LIST_Y, this.leftPos + PRICE_LIST_X + PRICE_LIST_W, this.topPos + PRICE_LIST_Y + PRICE_LIST_H, 0xFFF6F6F6);
        } else {
            UiSkin.drawPanel(graphics, PANEL_TEXTURE, this.leftPos + 167, this.topPos + 20, 286, 300);
            UiSkin.drawInset(graphics, INSET_TEXTURE, this.leftPos + 175, this.topPos + 48, 188, 264);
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
        if (this.configMode) {
            graphics.drawString(this.font, text("label.cargo_model"), MODEL_X, MODEL_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.cargo_info"), INFO_X, INFO_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.pool"), EDIT_LIST_X, EDIT_LIST_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.template_id"), EDIT_LIST_X, 222, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.x"), MODEL_X, OFFSET_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.y"), MODEL_X + 56, OFFSET_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.z"), MODEL_X + 112, OFFSET_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.sell_type_multipliers"), 313, 252, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.price_multiplier"), PRICE_MULTIPLIER_X, 285, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.market_id"), MARKET_ID_X, 285, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.sell_preference_ids"), PRICE_LIST_X, PRICE_LIST_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.weight"), EDIT_LIST_X, WEIGHT_LABEL_Y, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.display_count"), EDIT_LIST_X, DISPLAY_LABEL_Y, 0xFFFFFF, false);
            drawCargoModel(graphics);
            drawCargoInfo(graphics);
            drawTaskPool(graphics);
            drawPriceMultiplierList(graphics);
        } else {
            graphics.drawString(this.font, this.title, 177, 26, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.available_cargo"), USE_LIST_X, 20, 0xC8D6F0, false);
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
            int bg = selected ? 0xFF355A8A : 0x00000000;
            if (selected) {
                graphics.fill(x, y, x + EDIT_LIST_W, y + EDIT_ROW_H - 2, bg);
            }

            if (index >= this.taskPoolEntries.size()) {
                continue;
            }

            TaskListEntry entry = this.taskPoolEntries.get(index);
            if (!entry.icon().isEmpty()) {
                entry.icon().draw(graphics, x + 2, y + 2, 16, 16);
            }
            int primary = selected ? 0xFFFFFF : 0x202020;
            int secondary = selected ? 0xE6D38B : 0x5A4A13;
            graphics.drawString(this.font, trim(entry.title(), 118), x + 22, y + 3, primary, false);
            graphics.drawString(this.font, text("label.weight_short", entry.weight()), x + 22, y + 12, secondary, false);
        }
    }

    private void drawCargoModel(GuiGraphics graphics) {
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), MODEL_X + 12, MODEL_Y + 98, 0xA9B7C6, false);
            return;
        }
        if (!selected.icon().isEmpty()) {
            selected.icon().draw(graphics, MODEL_X + MODEL_W / 2 - 32, MODEL_Y + 52, 64, 64);
        }
        graphics.drawString(this.font, trim(selected.title(), MODEL_W - 24), MODEL_X + 12, MODEL_Y + 130, 0xFFFFFF, false);
    }

    private void drawCargoInfo(GuiGraphics graphics) {
        int y = INFO_Y + 8;
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), INFO_X + 6, y, 0x444444, false);
            return;
        }

        CargoDefinition definition = cargoDefinitionFor(selected.taskId());
        if (definition == null) {
            graphics.drawString(this.font, trim(text("missing_cargo_definition", selected.taskId()), INFO_W - 12), INFO_X + 6, y, 0xAA2222, false);
            return;
        }

        List<String> lines = List.of(
            text("info.id", definition.id()),
            text("info.name", definition.displayName()),
            text("info.template", definition.template()),
            text("info.type", safeString(definition.cargoType()).isBlank() ? "-" : definition.cargoType()),
            text("info.base_buy_price", definition.baseBuyPrice()),
            text("info.base_sell_price", definition.baseSellPrice()),
            text("info.currency", safeString(definition.currencyId()).isBlank() ? "-" : definition.currencyId()),
            text("info.max_owned", definition.maxOwned()),
            text("info.affixes", definition.affixes().size())
        );
        for (String line : lines) {
            graphics.drawString(this.font, trim(line, INFO_W - 12), INFO_X + 6, y, 0x202020, false);
            y += 12;
            if (y > INFO_Y + INFO_H - 12) {
                break;
            }
        }
    }

    private void drawPriceMultiplierList(GuiGraphics graphics) {
        for (int i = 0; i < PRICE_ROWS_VISIBLE; i++) {
            int index = this.priceMultiplierScrollOffset + i;
            int x = PRICE_LIST_X;
            int y = PRICE_LIST_Y + i * PRICE_ROW_H;
            boolean selected = index == this.selectedPriceMultiplierIndex;
            if (selected) {
                graphics.fill(x, y, x + PRICE_LIST_W, y + PRICE_ROW_H - 1, 0xFF355A8A);
            }
            if (index >= this.priceMultiplierEntries.size()) {
                continue;
            }
            PriceMultiplierEntry entry = this.priceMultiplierEntries.get(index);
            int color = selected ? 0xFFFFFF : 0x202020;
            graphics.drawString(this.font, trim(entry.cargoType() + " = " + entry.multiplier(), PRICE_LIST_W - 8), x + 4, y + 2, color, false);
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
            graphics.drawString(this.font, trim(text("footer.position", spawner.pointKey()), 176), USE_LIST_X, 178, 0xC8D6F0, false);
            graphics.drawString(this.font, trim(text("footer.sell_type_multipliers", safeString(spawner.getSellTypeMultipliersRaw())), 176), USE_LIST_X, 190, 0xA9B7C6, false);
            graphics.drawString(this.font, trim(text("footer.last_result", safeString(spawner.getLastResult())), 176), USE_LIST_X, 202, 0xE3D58C, false);
        }
    }

    private void updateModeVisibility() {
        boolean showConfig = this.configMode && canEdit();
        if (this.modeButton != null) {
            this.modeButton.visible = canEdit() && !showConfig;
            this.modeButton.setMessage(showConfig ? tr("button.buy") : tr("button.config"));
        }

        this.addTaskBox.visible = showConfig;
        this.displayCountBox.visible = showConfig;
        this.selectedWeightBox.visible = showConfig;
        this.sellTypeMultipliersBox.visible = false;
        this.spawnOffsetXBox.visible = showConfig;
        this.spawnOffsetYBox.visible = showConfig;
        this.spawnOffsetZBox.visible = showConfig;
        this.marketIdBox.visible = showConfig;
        this.priceTypeBox.visible = showConfig;
        this.priceMultiplierBox.visible = showConfig;
        this.addButton.visible = showConfig;
        this.saveWeightButton.visible = showConfig;
        this.removeButton.visible = showConfig;
        this.clearButton.visible = false;
        this.applyButton.visible = false;
        this.addPriceMultiplierButton.visible = showConfig;
        this.removePriceMultiplierButton.visible = showConfig;
        this.exitEditButton.visible = showConfig;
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

    private void clampPriceMultiplierScroll() {
        int maxOffset = Math.max(0, this.priceMultiplierEntries.size() - PRICE_ROWS_VISIBLE);
        this.priceMultiplierScrollOffset = Mth.clamp(this.priceMultiplierScrollOffset, 0, maxOffset);
    }

    private void setPriceMultiplierScrollOffset(int offset) {
        int maxOffset = Math.max(0, this.priceMultiplierEntries.size() - PRICE_ROWS_VISIBLE);
        this.priceMultiplierScrollOffset = Mth.clamp(offset, 0, maxOffset);
    }

    private TaskListEntry selectedTaskPoolEntry() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return null;
        }
        return this.taskPoolEntries.get(this.selectedTaskPoolIndex);
    }

    private CargoDefinition cargoDefinitionFor(long taskId) {
        Task task = TaskPanelTaskResolver.resolveClientTask(taskId);
        if (task instanceof ShipCargoSpawnTask spawnTask) {
            return CargoDefinitionReloadListener.INSTANCE.get(spawnTask.getCargoDefinitionId());
        }
        return null;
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

    private static String formatMultiplier(double value) {
        if (Math.rint(value) == value) {
            return String.valueOf((int) value);
        }
        String out = String.format(java.util.Locale.ROOT, "%.4f", value);
        while (out.contains(".") && out.endsWith("0")) {
            out = out.substring(0, out.length() - 1);
        }
        return out.endsWith(".") ? out.substring(0, out.length() - 1) : out;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }

    private record TaskListEntry(long taskId, String title, String subtitle, Icon icon, int weight) {
    }

    private record PriceMultiplierEntry(String cargoType, String multiplier) {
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

