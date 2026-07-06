package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.client.preview.CargoStructurePreview;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.network.TriggerCargoSpawnerPurchasePacket;
import cn.or15.vstrade.network.UpdateCargoSpawnerConfigPacket;
import cn.or15.vstrade.trade.CargoShippingLicense;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
    private static final ResourceLocation USE_DETAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_information.png");
    private static final ResourceLocation USE_MODEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_model.png");
    private static final ResourceLocation USE_LIST_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_list.png");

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
    private static final int USE_MODEL_H = 280;
    private static final int USE_LIST_X = 456;
    private static final int USE_LIST_Y = 35;
    private static final int USE_LIST_W = 146;
    private static final int USE_LIST_H = 281;
    private static final int USE_ROW_H = 32;
    private static final int USE_ROWS_VISIBLE = 8;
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
    private Button addButton;
    private Button saveWeightButton;
    private Button removeButton;
    private Button addPriceMultiplierButton;
    private Button removePriceMultiplierButton;
    private Button exitEditButton;

    private ScrollSlider taskPoolSlider;

    private List<TaskListEntry> displayedTasks = List.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private String feedbackMessage = "";
    private boolean feedbackSuccess = true;

    private final List<String> editCargoDefinitionIds = new ArrayList<>();
    private final Map<String, Integer> editWeights = new LinkedHashMap<>();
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

        this.spawnOffsetXBox = makeOffsetField(left + MODEL_X, top + OFFSET_Y, initialSpawnOffsetX());
        this.spawnOffsetYBox = makeOffsetField(left + MODEL_X + 56, top + OFFSET_Y, initialSpawnOffsetY());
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
            .pos(left + USE_CONFIG_BUTTON_X, top + USE_CONFIG_BUTTON_Y).size(72, 20).build());
        this.buyButton = this.addRenderableWidget(Button.builder(tr("button.buy"), button -> purchaseSelectedTask())
            .pos(left + USE_BUY_BUTTON_X, top + USE_BUY_BUTTON_Y).size(148, 20).build());
        this.addButton = this.addRenderableWidget(Button.builder(tr("button.add_cargo"), button -> addTasks())
            .pos(left + EDIT_LIST_X + 77, top + ADD_BUTTON_Y).size(76, 18).build());
        this.saveWeightButton = this.addRenderableWidget(Button.builder(tr("button.save_weight"), button -> saveSelectedWeight())
            .pos(left + EDIT_LIST_X + 77, top + SAVE_BUTTON_Y).size(76, 20).build());
        this.removeButton = this.addRenderableWidget(Button.builder(tr("button.remove_cargo"), button -> removeSelectedTask())
            .pos(left + EDIT_LIST_X, top + REMOVE_BUTTON_Y).size(75, 18).build());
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
        this.editCargoDefinitionIds.clear();
        this.editWeights.clear();
        this.editCargoDefinitionIds.addAll(CargoDefinitionSelection.parseCargoDefinitionIds(initialCargoDefinitionIdsRaw()));
        this.editWeights.putAll(CargoDefinitionSelection.parseCargoDefinitionWeights(initialWeightsRaw()));
        loadPriceMultipliers(initialSellTypeMultipliersRaw());
        this.displayCountBox.setValue(String.valueOf(initialDisplayCount()));
        rebuildTaskPoolEntries();
    }

    private void rebuildDisplayedTasks() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String cargoDefinitionId : CargoDefinitionSelection.parseCargoDefinitionIds(this.menu.getCargoDefinitionIdsRaw())) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
            if (definition == null) {
                entries.add(new TaskListEntry(cargoDefinitionId, text("missing_cargo_definition", cargoDefinitionId), CargoPricePreview.EMPTY, 1));
                continue;
            }
            entries.add(new TaskListEntry(cargoDefinitionId, definition.displayName(), this.menu.getSalePreview(cargoDefinitionId), 1));
        }
        this.displayedTasks = entries;
        this.selectedIndex = entries.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, entries.size() - 1);
        this.scrollOffset = 0;
    }

    private void rebuildTaskPoolEntries() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String cargoDefinitionId : this.editCargoDefinitionIds) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
            int weight = Math.max(1, this.editWeights.getOrDefault(cargoDefinitionId, 1));
            if (definition == null) {
                entries.add(new TaskListEntry(cargoDefinitionId, text("missing_cargo_definition", cargoDefinitionId), CargoPricePreview.EMPTY, weight));
            } else {
                entries.add(new TaskListEntry(cargoDefinitionId, definition.displayName(), CargoPricePreview.EMPTY, weight));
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
                return;
            }
        }
        this.priceMultiplierEntries.add(new PriceMultiplierEntry(type, multiplier));
        this.selectedPriceMultiplierIndex = this.priceMultiplierEntries.size() - 1;
        clampPriceMultiplierScroll();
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
        if (isLocked(this.displayedTasks.get(this.selectedIndex))) {
            return;
        }
        setFeedback(text("feedback.processing"), true);
        PacketDistributor.sendToServer(
            new TriggerCargoSpawnerPurchasePacket(this.menu.getBlockPos(), this.displayedTasks.get(this.selectedIndex).cargoDefinitionId())
        );
    }

    public void setFeedback(String message, boolean success) {
        this.feedbackMessage = message == null ? "" : message.trim();
        this.feedbackSuccess = success;
    }

    private void addTasks() {
        List<String> incoming = CargoDefinitionSelection.parseCargoDefinitionIds(value(this.addTaskBox));
        if (incoming.isEmpty()) {
            setFeedback(text("message.no_cargo_definition"), false);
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
        } else {
            setFeedback(text("message.already_in_pool"), false);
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
        int displayCount = parseDisplayCount();
        this.displayCountBox.setValue(String.valueOf(displayCount));
        PacketDistributor.sendToServer(new UpdateCargoSpawnerConfigPacket(
            this.menu.getBlockPos(),
            serializePriceMultipliers(),
            value(this.marketIdBox),
            CargoDefinitionSelection.serializeCargoDefinitionIds(this.editCargoDefinitionIds),
            displayCount,
            CargoDefinitionSelection.serializeCargoDefinitionWeights(this.editWeights),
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
            Rect list = fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                int row = relY / USE_ROW_H;
                int index = this.scrollOffset + row;
                if (index >= 0 && index < this.displayedTasks.size()) {
                    this.selectedIndex = index;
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
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.configMode) {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth, this.topPos + this.imageHeight, 0xCC161616);
            graphics.fill(this.leftPos + MODEL_X, this.topPos + MODEL_Y, this.leftPos + MODEL_X + MODEL_W, this.topPos + MODEL_Y + MODEL_H, 0xFF050505);
            graphics.fill(this.leftPos + INFO_X, this.topPos + INFO_Y, this.leftPos + INFO_X + INFO_W, this.topPos + INFO_Y + INFO_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + EDIT_LIST_X, this.topPos + EDIT_LIST_Y, this.leftPos + EDIT_LIST_X + EDIT_LIST_W, this.topPos + EDIT_LIST_Y + EDIT_LIST_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + PRICE_LIST_X, this.topPos + PRICE_LIST_Y, this.leftPos + PRICE_LIST_X + PRICE_LIST_W, this.topPos + PRICE_LIST_Y + PRICE_LIST_H, 0xFFF6F6F6);
        } else {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth, this.topPos + this.imageHeight, 0xCC161616);
            blitPanel(graphics, USE_DETAIL_TEXTURE, USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H);
            blitPanel(graphics, USE_MODEL_TEXTURE, USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H);
            blitPanel(graphics, USE_LIST_TEXTURE, USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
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
            graphics.drawString(this.font, text("label.details"), USE_DETAIL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.cargo_model"), USE_MODEL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.available_cargo"), USE_LIST_X, 20, 0xFFFFFF, false);
            drawUseCargoDetails(graphics);
            drawUseCargoModel(graphics);
            drawUseTaskList(graphics);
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
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), MODEL_X + 12, MODEL_Y + 98, 0xA9B7C6, false);
            return;
        }
        CargoStructurePreview.draw(graphics, this.font, this.menu.getStructurePreview(selected.cargoDefinitionId()), MODEL_X + 8, MODEL_Y + 14, MODEL_W - 16, 144, 0xA9B7C6, text("label.preview_unavailable"));
        graphics.drawString(this.font, trim(selected.title(), MODEL_W - 24), MODEL_X + 12, MODEL_Y + 130, 0xFFFFFF, false);
    }

    private void drawCargoInfo(GuiGraphics graphics) {
        int y = INFO_Y + 8;
        TaskListEntry selected = selectedTaskPoolEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), INFO_X + 6, y, 0x444444, false);
            return;
        }

        CargoDefinition definition = cargoDefinitionFor(selected.cargoDefinitionId());
        if (definition == null) {
            graphics.drawString(this.font, trim(text("missing_cargo_definition", selected.cargoDefinitionId()), INFO_W - 12), INFO_X + 6, y, 0xAA2222, false);
            return;
        }

        CargoDisplayInfo info = CargoDisplayInfo.fromDefinition(definition, this.menu.getStructurePreview(selected.cargoDefinitionId()));
        List<InfoLine> lines = List.of(
            new InfoLine(text("info.id", info.cargoDefinitionId()), 0x5B421F),
            new InfoLine(text("info.name", info.title()), 0x8A5A12),
            new InfoLine(text("info.template", definition.template()), 0x4A6173),
            new InfoLine(text("info.type", safeString(info.cargoType()).isBlank() ? "-" : info.cargoType()), 0x356B82),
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
            boolean locked = isLocked(entry);
            int primary = locked ? 0xFF9A9A9A : 0xF2F2F2;
            int secondary = locked ? 0xFFE08080 : selected ? 0xFFE08A : 0xD8B85C;
            graphics.drawString(this.font, trim(entry.title(), list.width() - textPad * 2), x + textPad, y + 4, primary, false);
            graphics.drawString(this.font, trim(locked ? lockedListSummary(entry) : useListSummary(entry), list.width() - textPad * 2), x + textPad, y + 16, secondary, false);
        }
    }

    private void drawUseCargoModel(GuiGraphics graphics) {
        Rect model = contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 8, 10);
        TaskListEntry selected = selectedDisplayedTask();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), model.x() + 4, model.y() + 122, 0xD0D0D0, false);
            drawTerminalFeedback(graphics);
            return;
        }

        CargoStructurePreview.draw(graphics, this.font, this.menu.getStructurePreview(selected.cargoDefinitionId()), model.x(), model.y(), model.width(), 150, 0xD0D0D0, text("label.preview_unavailable"));
        graphics.drawString(this.font, trim(selected.title(), model.width() - 8), model.x() + 4, model.y() + 156, 0xF2F2F2, false);
        int y = model.y() + 170;
        for (String line : previewLines(selected.pricePreview())) {
            graphics.drawString(this.font, trim(line, model.width() - 8), model.x() + 4, y, 0xD8B85C, false);
            y += 12;
        }
        drawTerminalFeedback(graphics);
    }

    private void drawTerminalFeedback(GuiGraphics graphics) {
        if (this.feedbackMessage.isBlank()) {
            return;
        }
        Rect model = contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 12, 12);
        int x = model.x();
        int y = model.y() + model.height() - 58;
        int width = model.width();
        int color = this.feedbackSuccess ? 0x8ED081 : 0xFF8A8A;
        int lineCount = 0;
        for (FormattedCharSequence line : this.font.split(Component.literal(this.feedbackMessage), width)) {
            graphics.drawString(this.font, line, x, y, color, false);
            y += 12;
            lineCount++;
            if (lineCount >= 4) {
                break;
            }
        }
    }

    private void drawUseCargoDetails(GuiGraphics graphics) {
        Rect detail = contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 6, 6);
        int y = detail.y();
        TaskListEntry selected = selectedDisplayedTask();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), detail.x(), y, 0xD0D0D0, false);
            drawTerminalDetails(graphics, y + 20);
            return;
        }

        CargoDefinition definition = cargoDefinitionFor(selected.cargoDefinitionId());
        CargoDisplayInfo info = CargoDisplayInfo.fromDefinition(definition, this.menu.getStructurePreview(selected.cargoDefinitionId()));
        List<InfoLine> lines = new ArrayList<>();
        lines.add(new InfoLine(text("detail.name", info.title().isBlank() ? selected.title() : info.title()), 0xFFDFAF));
        lines.add(new InfoLine(text("detail.cargo_type", safeString(info.cargoType()).isBlank() ? "-" : info.cargoType()), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.cargo_level", info.cargoLevel()), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.weight", CargoMassFormatter.format(info.mass())), 0x9ED9E8));
        lines.add(new InfoLine(text("detail.max_owned", info.maxOwned()), 0xC7D7E5));
        lines.add(new InfoLine(text("detail.max_integrity", info.maxIntegrity()), 0x8ED081));
        List<String> affixLines = new ArrayList<>();
        appendWrappedLines(affixLines, text("detail.affixes", info.affixDisplayText(text("detail.none"), text("detail.affix_separator"))), USE_DETAIL_W - 12);
        affixLines.forEach(line -> lines.add(new InfoLine(line, 0xC8A8FF)));
        lines.add(new InfoLine("", 0));
        lines.add(new InfoLine(text("detail.current_sell_price", currentSaleText(selected.pricePreview())), 0xFFD166));
        lines.add(new InfoLine(text("detail.yesterday", yesterdayText(selected.pricePreview())), 0xE7C77A));
        lines.add(new InfoLine("", 0));
        CargoSpawnerBlockEntity spawner = getSpawner();
        String marketId = initialMarketId();
        String sellPreference = spawner == null ? "" : safeString(spawner.getSellTypeMultipliersRaw());
        lines.add(new InfoLine(text("detail.market_id", marketId.isBlank() ? "-" : marketId), 0x75C9FF));
        lines.add(new InfoLine(text("detail.sell_preference", sellPreference.isBlank() ? "-" : sellPreference), 0x75C9FF));
        for (InfoLine line : lines) {
            if (!line.text().isBlank()) {
                graphics.drawString(this.font, trim(line.text(), detail.width()), detail.x(), y, line.color(), false);
            }
            y += 12;
            if (y > detail.y() + detail.height() - 9) {
                break;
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

    private void blitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        UiSkin.drawCaroversePanel(graphics, this.leftPos + x, this.topPos + y, width, height);
    }

    private void addTerminalDetailLines(List<String> lines) {
        CargoSpawnerBlockEntity spawner = getSpawner();
        String marketId = initialMarketId();
        String sellPreference = spawner == null ? "" : safeString(spawner.getSellTypeMultipliersRaw());
        lines.add(text("detail.market_id", marketId.isBlank() ? "-" : marketId));
        lines.add(text("detail.sell_preference", sellPreference.isBlank() ? "-" : sellPreference));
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
        this.spawnOffsetXBox.visible = showConfig;
        this.spawnOffsetYBox.visible = showConfig;
        this.spawnOffsetZBox.visible = showConfig;
        this.marketIdBox.visible = showConfig;
        this.priceTypeBox.visible = showConfig;
        this.priceMultiplierBox.visible = showConfig;
        this.addButton.visible = showConfig;
        this.saveWeightButton.visible = showConfig;
        this.removeButton.visible = showConfig;
        this.addPriceMultiplierButton.visible = showConfig;
        this.removePriceMultiplierButton.visible = showConfig;
        this.exitEditButton.visible = showConfig;
        this.taskPoolSlider.visible = showConfig && this.taskPoolEntries.size() > EDIT_ROWS_VISIBLE;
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

    private TaskListEntry selectedDisplayedTask() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.displayedTasks.size()) {
            return null;
        }
        return this.displayedTasks.get(this.selectedIndex);
    }

    private List<String> previewLines(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        return List.of(
            text("detail.current_sell_price", currentSaleText(safe)),
            text("detail.yesterday", yesterdayText(safe))
        );
    }

    private String useListSummary(TaskListEntry entry) {
        CargoDefinition definition = cargoDefinitionFor(entry.cargoDefinitionId());
        String level = definition == null ? "-" : definition.cargoLevel();
        return text("list.level_price", level, currentSaleText(entry.pricePreview()));
    }

    private String lockedListSummary(TaskListEntry entry) {
        CargoDefinition definition = cargoDefinitionFor(entry.cargoDefinitionId());
        String requiredLevel = definition == null ? "-" : definition.cargoLevel();
        return "SP".equals(requiredLevel)
            ? text("list.locked_special")
            : text("list.locked", requiredLevel);
    }

    private boolean isLocked(TaskListEntry entry) {
        if (entry == null) {
            return true;
        }
        CargoDefinition definition = cargoDefinitionFor(entry.cargoDefinitionId());
        return definition == null || !CargoShippingLicense.canPurchase(this.menu.getLicenseLevel(), definition.cargoLevel());
    }

    private void updateBuyButtonState() {
        if (this.buyButton != null) {
            this.buyButton.active = this.buyButton.visible && !isLocked(selectedDisplayedTask());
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

    private String yesterdayText(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        int delta = safe.deltaPercent();
        return delta > 0 ? "+" + delta + "%" : delta + "%";
    }

    private String priceText(String currencyId, int price) {
        if (price <= 0) {
            return text("value.free");
        }
        String currencyName = CargoDisplayInfo.currencyName(currencyId);
        return currencyName.isBlank() ? String.valueOf(price) : currencyName + " x" + price;
    }

    private CargoDefinition cargoDefinitionFor(String cargoDefinitionId) {
        return CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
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

    private record TaskListEntry(String cargoDefinitionId, String title, CargoPricePreview pricePreview, int weight) {
    }

    private record PriceMultiplierEntry(String cargoType, String multiplier) {
    }

    private record InfoLine(String text, int color) {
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


