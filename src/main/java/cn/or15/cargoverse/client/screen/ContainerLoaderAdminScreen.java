package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.ShipSensorRangePreview;
import cn.or15.cargoverse.network.UpdateContainerLoaderTradePointPacket;
import cn.or15.cargoverse.network.UpdateCargoUnloaderTradePointPacket;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Administrator editor for the world-space container loader. */
public final class ContainerLoaderAdminScreen extends Screen {
    private static final String LOADER_LANG =
        "screen.cargoverse.container_loader_admin.";
    private static final String UNLOADER_LANG =
        "screen.cargoverse.cargo_handling_terminal.";
    private static final int PANEL_WIDTH = 390;
    private static final int PANEL_HEIGHT = 224;
    private static final int FIELD_HEIGHT = 20;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED_TEXT = 0xFF9D927F;
    private final BlockPos blockPos;
    private final String initialTradePointId;
    private final int initialOffsetX;
    private final int initialOffsetY;
    private final int initialOffsetZ;
    private final int initialWidthX;
    private final int initialWidthY;
    private final int initialWidthZ;
    private final boolean cargoUnloader;
    private final String lang;
    private EditBox tradePointIdBox;
    private EditBox offsetXBox;
    private EditBox offsetYBox;
    private EditBox offsetZBox;
    private EditBox widthXBox;
    private EditBox widthYBox;
    private EditBox widthZBox;
    private Button previewButton;
    private String lastSentConfig = "";

    public ContainerLoaderAdminScreen(BlockPos blockPos, String tradePointId,
                                      int offsetX, int offsetY, int offsetZ,
                                      int widthX, int widthY, int widthZ) {
        this(blockPos, tradePointId, offsetX, offsetY, offsetZ, widthX,
            widthY, widthZ, false);
    }

    public ContainerLoaderAdminScreen(BlockPos blockPos, String tradePointId,
                                      int offsetX, int offsetY, int offsetZ,
                                      int widthX, int widthY, int widthZ,
                                      boolean cargoUnloader) {
        super(Component.translatable((cargoUnloader ? UNLOADER_LANG
            : LOADER_LANG) + "config.title"));
        this.blockPos = blockPos.immutable();
        this.initialTradePointId = TradePointIds.effective(tradePointId);
        this.initialOffsetX = offsetX;
        this.initialOffsetY = offsetY;
        this.initialOffsetZ = offsetZ;
        this.initialWidthX = widthX;
        this.initialWidthY = widthY;
        this.initialWidthZ = widthZ;
        this.cargoUnloader = cargoUnloader;
        this.lang = cargoUnloader ? UNLOADER_LANG : LOADER_LANG;
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePointIdBox = field(left + 18, top + 47, PANEL_WIDTH - 36,
            this.initialTradePointId, TradePointIds.MAX_LENGTH, false);
        this.offsetXBox = numericField(left + 52, top + 92,
            this.initialOffsetX, true);
        this.offsetYBox = numericField(left + 166, top + 92,
            this.initialOffsetY, true);
        this.offsetZBox = numericField(left + 280, top + 92,
            this.initialOffsetZ, true);
        this.widthXBox = numericField(left + 52, top + 137,
            this.initialWidthX, false);
        this.widthYBox = numericField(left + 166, top + 137,
            this.initialWidthY, false);
        this.widthZBox = numericField(left + 280, top + 137,
            this.initialWidthZ, false);
        addRenderableWidget(Button.builder(Component.translatable(
                this.lang + "button.save_config"), button -> save())
            .pos(left + 52, top + 171).size(126, 20).build());
        this.previewButton = addRenderableWidget(Button.builder(
                Component.translatable(this.lang + "button.preview"),
                button -> toggleRangePreview())
            .pos(left + 212, top + 171).size(126, 20).build());
        setInitialFocus(this.tradePointIdBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH,
            PANEL_HEIGHT);
        graphics.drawCenteredString(this.font, this.title, this.width / 2,
            top + 12, TEXT);
        graphics.drawString(this.font, Component.translatable(
            this.lang + "config.trade_point"), left + 18, top + 34, TEXT, false);
        drawAxisRow(graphics, left, top + 79,
            Component.translatable(this.lang + "config.offset"));
        drawAxisRow(graphics, left, top + 124,
            Component.translatable(this.lang + "config.size"));
        graphics.drawCenteredString(this.font, Component.translatable(
            this.lang + "config.range_note"), this.width / 2, top + 202,
            MUTED_TEXT);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawAxisRow(GuiGraphics graphics, int left, int y,
                             Component label) {
        graphics.drawString(this.font, label, left + 18, y, TEXT, false);
        graphics.drawString(this.font, "X", left + 38, y + 18, TEXT, false);
        graphics.drawString(this.font, "Y", left + 152, y + 18, TEXT, false);
        graphics.drawString(this.font, "Z", left + 266, y + 18, TEXT, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isEditing() && this.minecraft != null
            && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private EditBox field(int x, int y, int width, String value,
                          int maxLength, boolean signed) {
        EditBox box = new EditBox(this.font, x, y, width, FIELD_HEIGHT,
            Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        if (maxLength <= 4) {
            box.setFilter(text -> text.isEmpty()
                || text.matches(signed ? "-?\\d{0,3}" : "\\d{0,2}"));
        }
        return addRenderableWidget(box);
    }

    private EditBox numericField(int x, int y, int value, boolean signed) {
        return field(x, y, 76, String.valueOf(value), signed ? 4 : 2,
            signed);
    }

    private boolean isEditing() {
        return List.of(this.tradePointIdBox, this.offsetXBox, this.offsetYBox,
            this.offsetZBox, this.widthXBox, this.widthYBox, this.widthZBox)
            .stream().anyMatch(EditBox::isFocused);
    }

    private void save() {
        Config config = currentConfig();
        String signature = config.toString();
        if (signature.equals(this.lastSentConfig)) return;
        this.lastSentConfig = signature;
        if (this.cargoUnloader) {
            PacketDistributor.sendToServer(new UpdateCargoUnloaderTradePointPacket(
                this.blockPos, config.tradePointId, config.offsetX,
                config.offsetY, config.offsetZ, config.widthX, config.widthY,
                config.widthZ));
        } else {
            PacketDistributor.sendToServer(new UpdateContainerLoaderTradePointPacket(
                this.blockPos, config.tradePointId, config.offsetX,
                config.offsetY, config.offsetZ, config.widthX, config.widthY,
                config.widthZ));
        }
    }

    private void toggleRangePreview() {
        if (this.minecraft == null || this.minecraft.level == null) return;
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.blockPos)) {
            ShipSensorRangePreview.clear();
        } else {
            Config config = currentConfig();
            ShipSensorRangePreview.show(this.minecraft.level, this.blockPos,
                config.offsetX, config.offsetY, config.offsetZ, config.widthX,
                config.widthY, config.widthZ);
        }
        this.previewButton.setMessage(Component.translatable(
            ShipSensorRangePreview.isActive(this.minecraft.level, this.blockPos)
                ? "screen.cargoverse.sell_terminal.button.hide"
                : this.lang + "button.preview"));
    }

    private Config currentConfig() {
        String tradePoint = TradePointIds.normalize(this.tradePointIdBox == null
            ? this.initialTradePointId : this.tradePointIdBox.getValue());
        if (tradePoint.isBlank()) tradePoint = TradePointIds.DEFAULT;
        return new Config(tradePoint,
            parse(this.offsetXBox, this.initialOffsetX, -64, 64),
            parse(this.offsetYBox, this.initialOffsetY, -64, 64),
            parse(this.offsetZBox, this.initialOffsetZ, -64, 64),
            parse(this.widthXBox, this.initialWidthX, 1, 64),
            parse(this.widthYBox, this.initialWidthY, 1, 64),
            parse(this.widthZBox, this.initialWidthZ, 1, 64));
    }

    private static int parse(EditBox box, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max,
                Integer.parseInt(box.getValue())));
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private record Config(String tradePointId, int offsetX, int offsetY,
                          int offsetZ, int widthX, int widthY, int widthZ) {
    }
}
