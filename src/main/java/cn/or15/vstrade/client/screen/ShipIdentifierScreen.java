package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.client.preview.CargoStructurePreview;
import cn.or15.vstrade.client.preview.ShipSensorRangePreview;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.network.TriggerShipIdentifierBuybackPacket;
import cn.or15.vstrade.network.TriggerShipIdentifierScanPacket;
import cn.or15.vstrade.network.UpdateShipIdentifierConfigPacket;
import net.minecraft.client.gui.GuiGraphics;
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
import java.util.List;

public class ShipIdentifierScreen extends AbstractContainerScreen<ShipIdentifierMenu> {
    private static final int BG_WIDTH = 620;
    private static final int BG_HEIGHT = 340;
    private static final String LANG = "screen.cargoverse.sell_terminal.";
    private static final ResourceLocation USE_DETAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_information.png");
    private static final ResourceLocation USE_MODEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_model.png");
    private static final ResourceLocation USE_LIST_TEXTURE = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/terminal_front/cargo_list.png");

    private static final int ADD_BUTTON_Y = 255;
    private static final int REMOVE_BUTTON_Y = 255;
    private static final int WIDTH_LABEL_Y = 283;
    private static final int WIDTH_BOX_Y = 294;
    private static final int OFFSET_LABEL_Y = 251;
    private static final int OFFSET_BOX_Y = 263;
    private static final int APPLY_BUTTON_Y = 315;
    private static final int PREVIEW_BUTTON_Y = 315;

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
    private static final int USE_BUYBACK_BUTTON_X = 18;
    private static final int USE_BUYBACK_BUTTON_Y = 272;
    private static final int USE_SCAN_BUTTON_X = 18;
    private static final int USE_SCAN_BUTTON_Y = 295;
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
    private static final int PREFERENCE_LIST_X = 188;
    private static final int PREFERENCE_LIST_Y = 262;
    private static final int PREFERENCE_LIST_W = 122;
    private static final int PREFERENCE_LIST_H = 73;
    private static final int PREFERENCE_ROW_H = 13;
    private static final int PREFERENCE_ROWS_VISIBLE = 5;
    private static final int BUY_TYPE_X = 315;
    private static final int BUY_TYPE_Y = 266;
    private static final int PRICE_MULTIPLIER_X = 315;
    private static final int PRICE_MULTIPLIER_Y = 299;
    private static final int MARKET_ID_X = 371;
    private static final int MARKET_ID_Y = 299;

    private boolean configMode;

    private EditBox addTaskBox;
    private EditBox marketIdBox;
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

    private List<PreviewEntry> previewEntries = List.of();
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private String feedbackMessage = "";
    private boolean feedbackSuccess = true;

    private final List<String> editCargoDefinitionIds = new ArrayList<>();
    private List<TaskListEntry> taskPoolEntries = List.of();
    private int selectedTaskPoolIndex = -1;
    private int taskPoolScrollOffset = 0;
    private final List<PriceMultiplierEntry> priceMultiplierEntries = new ArrayList<>();
    private int selectedPriceMultiplierIndex = -1;
    private int priceMultiplierScrollOffset = 0;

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

        this.addTaskBox = makeField(left + EDIT_LIST_X + 1, top + 235, 150, "", 2048);
        this.marketIdBox = makeField(left + MARKET_ID_X, top + MARKET_ID_Y, 50, this.menu.getMarketId(), 64);
        this.priceTypeBox = makeField(left + BUY_TYPE_X, top + BUY_TYPE_Y, 105, "", 128);
        this.priceMultiplierBox = makeField(left + PRICE_MULTIPLIER_X, top + PRICE_MULTIPLIER_Y, 50, "1.0", 16);
        this.priceMultiplierBox.setFilter(text -> text.isEmpty() || text.matches("\\d{0,4}(\\.\\d{0,4})?"));
        this.scanOffsetXBox = makeOffsetField(left + MODEL_X, top + OFFSET_BOX_Y, this.menu.getScanOffsetX());
        this.scanOffsetYBox = makeOffsetField(left + MODEL_X + 56, top + OFFSET_BOX_Y, this.menu.getScanOffsetY());
        this.scanOffsetZBox = makeOffsetField(left + MODEL_X + 112, top + OFFSET_BOX_Y, this.menu.getScanOffsetZ());
        this.widthXBox = makeNumericField(left + MODEL_X, top + WIDTH_BOX_Y, this.menu.getWidthX());
        this.widthYBox = makeNumericField(left + MODEL_X + 56, top + WIDTH_BOX_Y, this.menu.getWidthY());
        this.widthZBox = makeNumericField(left + MODEL_X + 112, top + WIDTH_BOX_Y, this.menu.getWidthZ());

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
            .pos(left + 524, top + APPLY_BUTTON_Y).size(76, 20).build());
        this.previewButton = this.addRenderableWidget(Button.builder(previewButtonLabel(), button -> togglePreview())
            .pos(left + 130, top + PREVIEW_BUTTON_Y).size(54, 19).build());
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
        this.editCargoDefinitionIds.clear();
        this.editCargoDefinitionIds.addAll(CargoDefinitionSelection.parseCargoDefinitionIds(this.menu.getCargoDefinitionIdsRaw()));
        loadPriceMultipliers(this.menu.getBuyTypeMultipliersRaw());
        rebuildTaskPoolEntries();
    }

    private void loadPriceMultipliers(String raw) {
        this.priceMultiplierEntries.clear();
        for (String token : safe(raw).split("[,\\n\\r]+")) {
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

    private void rebuildTaskPoolEntries() {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String cargoDefinitionId : this.editCargoDefinitionIds) {
            CargoDefinition definition = cargoDefinitionFor(cargoDefinitionId);
            if (definition == null) {
                entries.add(new TaskListEntry(cargoDefinitionId, text("missing_cargo_definition", cargoDefinitionId)));
            } else {
                entries.add(new TaskListEntry(cargoDefinitionId, definition.displayName()));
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
            CargoDefinition definition = cargoDefinitionFor(entry.cargoDefinitionId());
            String title = entry.title();
            if (title == null || title.isBlank()) {
                title = definition == null ? ("货柜 " + entry.shipId()) : definition.displayName();
            }
            out.add(new PreviewEntry(entry.shipId(), entry.cargoDefinitionId(), entry.cargoLevel(), title, entry.pricePreview()));
        }
        this.previewEntries = out;
        this.selectedIndex = out.isEmpty() ? -1 : Mth.clamp(this.selectedIndex, 0, out.size() - 1);
        this.scrollOffset = 0;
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
        this.addTaskBox.visible = editing;
        this.marketIdBox.visible = editing;
        this.priceTypeBox.visible = editing;
        this.priceMultiplierBox.visible = editing;
        this.scanOffsetXBox.visible = editing;
        this.scanOffsetYBox.visible = editing;
        this.scanOffsetZBox.visible = editing;
        this.widthXBox.visible = editing;
        this.widthYBox.visible = editing;
        this.widthZBox.visible = editing;
        this.addButton.visible = editing;
        this.removeButton.visible = editing;
        this.exitEditButton.visible = editing;
        this.previewButton.visible = editing;
        this.addPriceMultiplierButton.visible = editing;
        this.removePriceMultiplierButton.visible = editing;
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

        boolean changed = false;
        for (String cargoDefinitionId : incoming) {
            if (cargoDefinitionFor(cargoDefinitionId) == null) {
                continue;
            }
            if (!this.editCargoDefinitionIds.contains(cargoDefinitionId)) {
                this.editCargoDefinitionIds.add(cargoDefinitionId);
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

    private void removeSelectedTask() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return;
        }

        String cargoDefinitionId = this.taskPoolEntries.get(this.selectedTaskPoolIndex).cargoDefinitionId();
        this.editCargoDefinitionIds.remove(cargoDefinitionId);
        if (this.selectedTaskPoolIndex >= this.editCargoDefinitionIds.size()) {
            this.selectedTaskPoolIndex = this.editCargoDefinitionIds.size() - 1;
        }
        rebuildTaskPoolEntries();
    }

    private void scanNow() {
        PacketDistributor.sendToServer(new TriggerShipIdentifierScanPacket(this.menu.getBlockPos()));
    }

    private void buybackSelected() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.previewEntries.size()) {
            return;
        }
        PreviewEntry selected = this.previewEntries.get(this.selectedIndex);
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
        this.feedbackMessage = message == null ? "" : message.trim();
        this.feedbackSuccess = success;
    }

    private void applySettings() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            return;
        }
        int widthX = parseBox(this.widthXBox, sensor.getScanWidthX());
        int widthY = parseBox(this.widthYBox, sensor.getScanWidthY());
        int widthZ = parseBox(this.widthZBox, sensor.getScanWidthZ());
        String buyTypeMultipliersRaw = serializePriceMultipliers();
        String marketId = parseText(this.marketIdBox, sensor.getMarketId(), 64);
        int scanOffsetX = parseOffsetBox(this.scanOffsetXBox, sensor.getScanOffsetX());
        int scanOffsetY = parseOffsetBox(this.scanOffsetYBox, sensor.getScanOffsetY());
        int scanOffsetZ = parseOffsetBox(this.scanOffsetZBox, sensor.getScanOffsetZ());
        String cargoDefinitionIdsRaw = CargoDefinitionSelection.serializeCargoDefinitionIds(this.editCargoDefinitionIds);

        this.marketIdBox.setValue(marketId);
        this.scanOffsetXBox.setValue(String.valueOf(scanOffsetX));
        this.scanOffsetYBox.setValue(String.valueOf(scanOffsetY));
        this.scanOffsetZBox.setValue(String.valueOf(scanOffsetZ));
        this.widthXBox.setValue(String.valueOf(widthX));
        this.widthYBox.setValue(String.valueOf(widthY));
        this.widthZBox.setValue(String.valueOf(widthZ));

        PacketDistributor.sendToServer(new UpdateShipIdentifierConfigPacket(
            this.menu.getBlockPos(),
            buyTypeMultipliersRaw,
            marketId,
            cargoDefinitionIdsRaw,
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
            relX = (int) mouseX - this.leftPos - PREFERENCE_LIST_X;
            relY = (int) mouseY - this.topPos - PREFERENCE_LIST_Y;
            if (relX >= 0 && relX < PREFERENCE_LIST_W && relY >= 0 && relY < PREFERENCE_LIST_H) {
                if (scrollY > 0) {
                    setPriceMultiplierScrollOffset(this.priceMultiplierScrollOffset - 1);
                } else if (scrollY < 0) {
                    setPriceMultiplierScrollOffset(this.priceMultiplierScrollOffset + 1);
                }
                return true;
            }
        } else if (this.previewEntries.size() > USE_ROWS_VISIBLE) {
            Rect list = fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - this.leftPos - list.x();
            int relY = (int) mouseY - this.topPos - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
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
            relX = (int) mouseX - this.leftPos - PREFERENCE_LIST_X;
            relY = (int) mouseY - this.topPos - PREFERENCE_LIST_Y;
            if (relX >= 0 && relX < PREFERENCE_LIST_W && relY >= 0 && relY < PREFERENCE_LIST_H) {
                int row = relY / PREFERENCE_ROW_H;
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
                if (index >= 0 && index < this.previewEntries.size()) {
                    this.selectedIndex = index;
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
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.configMode) {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth, this.topPos + this.imageHeight, 0xCC161616);
            graphics.fill(this.leftPos + MODEL_X, this.topPos + MODEL_Y, this.leftPos + MODEL_X + MODEL_W, this.topPos + MODEL_Y + MODEL_H, 0xFF050505);
            graphics.fill(this.leftPos + INFO_X, this.topPos + INFO_Y, this.leftPos + INFO_X + INFO_W, this.topPos + INFO_Y + INFO_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + EDIT_LIST_X, this.topPos + EDIT_LIST_Y, this.leftPos + EDIT_LIST_X + EDIT_LIST_W, this.topPos + EDIT_LIST_Y + EDIT_LIST_H, 0xFFF6F6F6);
            graphics.fill(this.leftPos + PREFERENCE_LIST_X, this.topPos + PREFERENCE_LIST_Y, this.leftPos + PREFERENCE_LIST_X + PREFERENCE_LIST_W, this.topPos + PREFERENCE_LIST_Y + PREFERENCE_LIST_H, 0xFFF6F6F6);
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
        if (this.configMode && canEdit()) {
            graphics.drawString(this.font, text("label.cargo_model"), MODEL_X, MODEL_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.cargo_info"), INFO_X, INFO_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.buyback_list"), EDIT_LIST_X, EDIT_LIST_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.add_cargo_definition"), EDIT_LIST_X, 222, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.x"), MODEL_X, OFFSET_BOX_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.y"), MODEL_X + 56, OFFSET_BOX_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("axis.z"), MODEL_X + 112, OFFSET_BOX_Y - 12, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.width_x"), MODEL_X, WIDTH_LABEL_Y, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.width_y"), MODEL_X + 56, WIDTH_LABEL_Y, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.width_z"), MODEL_X + 112, WIDTH_LABEL_Y, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.buy_type_multipliers"), BUY_TYPE_X, BUY_TYPE_Y - 14, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.price_multiplier"), PRICE_MULTIPLIER_X, PRICE_MULTIPLIER_Y - 14, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.market_id"), MARKET_ID_X, MARKET_ID_Y - 14, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.buy_preference_ids"), PREFERENCE_LIST_X, PREFERENCE_LIST_Y - 12, 0xFFFFFF, false);
            drawTaskPool(graphics);
            drawCargoModel(graphics);
            drawCargoInfo(graphics);
            drawPriceMultiplierList(graphics);
        } else {
            graphics.drawString(this.font, text("label.details"), USE_DETAIL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.cargo_model"), USE_MODEL_X, 20, 0xFFFFFF, false);
            graphics.drawString(this.font, text("label.available_cargo"), USE_LIST_X, 20, 0xFFFFFF, false);
            drawUseCargoDetails(graphics);
            drawUseCargoModel(graphics);
            drawPreviewList(graphics);
        }
    }

    private void drawTaskPool(GuiGraphics graphics) {
        for (int i = 0; i < EDIT_ROWS_VISIBLE; i++) {
            int index = this.taskPoolScrollOffset + i;
            int x = EDIT_LIST_X;
            int y = EDIT_LIST_Y + i * EDIT_ROW_H;
            boolean selected = index == this.selectedTaskPoolIndex;
            if (selected) {
                graphics.fill(x, y, x + EDIT_LIST_W, y + EDIT_ROW_H - 2, 0xFF355A8A);
            }

            if (index >= this.taskPoolEntries.size()) {
                continue;
            }

            TaskListEntry entry = this.taskPoolEntries.get(index);
            graphics.drawString(this.font, trim(entry.title(), 118), x + 22, y + 5, selected ? 0xFFFFFF : 0x202020, false);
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
            new InfoLine(text("info.type", safe(info.cargoType()).isBlank() ? "-" : info.cargoType()), 0x356B82),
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

    private void drawPreviewList(GuiGraphics graphics) {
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
            if (index >= this.previewEntries.size()) {
                continue;
            }

            PreviewEntry entry = this.previewEntries.get(index);
            int primary = entry.isAvailable() ? 0xF2F2F2 : 0x929292;
            int secondary = entry.isAvailable() ? (selected ? 0xFFE08A : 0xD8B85C) : 0x777777;
            graphics.drawString(this.font, trim(entry.title(), list.width() - textPad * 2), x + textPad, y + 4, primary, false);
            graphics.drawString(this.font, trim(previewListSummary(entry), list.width() - textPad * 2), x + textPad, y + 16, secondary, false);
        }
    }

    private void drawUseCargoModel(GuiGraphics graphics) {
        Rect model = contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 8, 10);
        PreviewEntry selected = selectedPreviewEntry();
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
        PreviewEntry selected = selectedPreviewEntry();
        if (selected == null) {
            graphics.drawString(this.font, text("label.no_cargo_selected"), detail.x(), y, 0xD0D0D0, false);
            drawTerminalDetails(graphics, y + 20);
            return;
        }

        List<InfoLine> lines = new ArrayList<>();
        CargoDefinition definition = cargoDefinitionFor(selected.cargoDefinitionId());
        CargoDisplayInfo info = CargoDisplayInfo.fromDefinition(definition, this.menu.getStructurePreview(selected.cargoDefinitionId()));
        lines.add(new InfoLine(text("info.name", selected.title().isBlank() ? info.title() : selected.title()), 0xFFDFAF));
        lines.add(new InfoLine(text("info.level", selected.cargoLevel().isBlank() ? info.cargoLevel() : selected.cargoLevel()), 0x9ED9E8));
        lines.add(new InfoLine(text("info.weight", CargoMassFormatter.format(info.mass())), 0x9ED9E8));
        lines.add(new InfoLine(text("info.ship_id", selected.isAvailable() ? selected.shipId() : "-"), 0xC7D7E5));
        List<String> previewLines = previewLines(selected.pricePreview());
        for (int i = 0; i < previewLines.size(); i++) {
            lines.add(new InfoLine(previewLines.get(i), i == 0 ? 0xFFD166 : i == 1 ? 0xE7C77A : 0x8ED081));
        }
        lines.add(new InfoLine("", 0));
        lines.add(new InfoLine(text("footer.buy_type_multipliers", safe(this.menu.getBuyTypeMultipliersRaw())), 0x75C9FF));
        lines.add(new InfoLine(text("footer.market_id", effectiveMarketLabel()), 0x75C9FF));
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
        List<String> lines = List.of(
            text("footer.buy_type_multipliers", safe(this.menu.getBuyTypeMultipliersRaw())),
            text("footer.market_id", effectiveMarketLabel())
        );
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

    private void drawPriceMultiplierList(GuiGraphics graphics) {
        for (int i = 0; i < PREFERENCE_ROWS_VISIBLE; i++) {
            int index = this.priceMultiplierScrollOffset + i;
            int x = PREFERENCE_LIST_X;
            int y = PREFERENCE_LIST_Y + i * PREFERENCE_ROW_H;
            boolean selected = index == this.selectedPriceMultiplierIndex;
            if (selected) {
                graphics.fill(x, y, x + PREFERENCE_LIST_W, y + PREFERENCE_ROW_H - 1, 0xFF355A8A);
            }
            if (index >= this.priceMultiplierEntries.size()) {
                continue;
            }
            PriceMultiplierEntry entry = this.priceMultiplierEntries.get(index);
            int color = selected ? 0xFFFFFF : 0x202020;
            graphics.drawString(this.font, trim(entry.cargoType() + " = " + entry.multiplier(), PREFERENCE_LIST_W - 8), x + 4, y + 2, color, false);
        }
    }

    private String effectiveMarketLabel() {
        String marketId = safe(this.menu.getMarketId());
        if (!marketId.isBlank()) {
            return marketId;
        }
        return this.menu.getBlockPos().getX() + "," + this.menu.getBlockPos().getY() + "," + this.menu.getBlockPos().getZ();
    }

    private List<String> previewLines(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        List<String> lines = new ArrayList<>();
        lines.add(text("preview.current_price", priceText(safe.currencyId(), safe.currentPrice())));
        lines.add(text("preview.yesterday", deltaText(safe.deltaPercent())));
        lines.add(text("preview.integrity", Math.round(safe.integrityRatio() * 100.0D)));
        if (safe.invalid()) {
            lines.add(text("preview.invalid", safe.invalidReason()));
        }
        return lines;
    }

    private String priceText(String currencyId, int price) {
        if (price <= 0) {
            return text("value.free");
        }
        String currencyName = CargoDisplayInfo.currencyName(currencyId);
        return currencyName.isBlank() ? String.valueOf(price) : currencyName + " x" + price;
    }

    private String deltaText(int delta) {
        return delta > 0 ? "+" + delta + "%" : delta + "%";
    }

    private String previewListSummary(PreviewEntry entry) {
        CargoPricePreview preview = entry.pricePreview() == null ? CargoPricePreview.EMPTY : entry.pricePreview();
        return text("list.level_price", entry.cargoLevel(), priceText(preview.currencyId(), preview.currentPrice()));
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
            int widthX = parseBox(this.widthXBox, sensor.getScanWidthX());
            int widthY = parseBox(this.widthYBox, sensor.getScanWidthY());
            int widthZ = parseBox(this.widthZBox, sensor.getScanWidthZ());
            int scanOffsetX = parseOffsetBox(this.scanOffsetXBox, sensor.getScanOffsetX());
            int scanOffsetY = parseOffsetBox(this.scanOffsetYBox, sensor.getScanOffsetY());
            int scanOffsetZ = parseOffsetBox(this.scanOffsetZBox, sensor.getScanOffsetZ());
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), scanOffsetX, scanOffsetY, scanOffsetZ, widthX, widthY, widthZ);
        }
        refreshPreviewButton();
    }

    private void updatePreview(int scanOffsetX, int scanOffsetY, int scanOffsetZ, int widthX, int widthY, int widthZ) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos())) {
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), scanOffsetX, scanOffsetY, scanOffsetZ, widthX, widthY, widthZ);
        }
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

    private void clampPriceMultiplierScroll() {
        int maxOffset = Math.max(0, this.priceMultiplierEntries.size() - PREFERENCE_ROWS_VISIBLE);
        this.priceMultiplierScrollOffset = Mth.clamp(this.priceMultiplierScrollOffset, 0, maxOffset);
    }

    private void setPriceMultiplierScrollOffset(int offset) {
        int maxOffset = Math.max(0, this.priceMultiplierEntries.size() - PREFERENCE_ROWS_VISIBLE);
        this.priceMultiplierScrollOffset = Mth.clamp(offset, 0, maxOffset);
    }

    private TaskListEntry selectedTaskPoolEntry() {
        if (this.selectedTaskPoolIndex < 0 || this.selectedTaskPoolIndex >= this.taskPoolEntries.size()) {
            return null;
        }
        return this.taskPoolEntries.get(this.selectedTaskPoolIndex);
    }

    private PreviewEntry selectedPreviewEntry() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.previewEntries.size()) {
            return null;
        }
        return this.previewEntries.get(this.selectedIndex);
    }

    private CargoDefinition cargoDefinitionFor(String cargoDefinitionId) {
        return CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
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

    private record PreviewEntry(long shipId, String cargoDefinitionId, String cargoLevel, String title, CargoPricePreview pricePreview) {
        boolean isAvailable() {
            return this.shipId > 0L && (this.pricePreview == null || this.pricePreview.available());
        }
    }

    private record TaskListEntry(String cargoDefinitionId, String title) {
    }

    private record PriceMultiplierEntry(String cargoType, String multiplier) {
    }

    private record InfoLine(String text, int color) {
    }
}


