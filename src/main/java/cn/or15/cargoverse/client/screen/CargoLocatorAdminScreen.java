package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.client.preview.ShipSensorRangePreview;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.network.UpdateCargoLocatorConfigPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Shared administrator editor for loading, unloading and spawn locator blocks. */
public final class CargoLocatorAdminScreen extends Screen {
    private static final String LANG = "screen.cargoverse.cargo_locator_admin.";
    private static final int PANEL_WIDTH = 430;
    private static final int PANEL_HEIGHT = 238;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFF9D927F;
    private final BlockPos pos;
    private final CargoLocatorType type;
    private final String locatorId;
    private final int[] initial;
    private EditBox offsetX;
    private EditBox offsetY;
    private EditBox offsetZ;
    private EditBox widthX;
    private EditBox widthY;
    private EditBox widthZ;
    private Button previewButton;
    private String lastSent = "";

    public CargoLocatorAdminScreen(BlockPos pos, CargoLocatorType type,
                                   String locatorId, int offsetX, int offsetY,
                                   int offsetZ, int widthX, int widthY,
                                   int widthZ) {
        super(Component.translatable(LANG + "title",
            Component.translatable(type.translationKey())));
        this.pos = pos.immutable();
        this.type = type;
        this.locatorId = locatorId;
        this.initial = new int[]{offsetX, offsetY, offsetZ,
            widthX, widthY, widthZ};
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        EditBox id = new EditBox(this.font, left + 18, top + 47,
            PANEL_WIDTH - 132, 20, Component.empty());
        id.setMaxLength(192);
        id.setValue(this.locatorId);
        id.setEditable(false);
        addRenderableWidget(id);
        addRenderableWidget(Button.builder(Component.translatable(LANG + "copy_id"),
            button -> {
                if (this.minecraft != null) {
                    this.minecraft.keyboardHandler.setClipboard(this.locatorId);
                }
            }).pos(left + PANEL_WIDTH - 106, top + 47).size(88, 20).build());
        this.offsetX = number(left + 60, top + 94, this.initial[0], true);
        this.offsetY = number(left + 186, top + 94, this.initial[1], true);
        this.offsetZ = number(left + 312, top + 94, this.initial[2], true);
        this.widthX = number(left + 60, top + 139, this.initial[3], false);
        this.widthY = number(left + 186, top + 139, this.initial[4], false);
        this.widthZ = number(left + 312, top + 139, this.initial[5], false);
        addRenderableWidget(Button.builder(Component.translatable(LANG + "save"),
            button -> save()).pos(left + 72, top + 176).size(126, 20).build());
        this.previewButton = addRenderableWidget(Button.builder(
            Component.translatable(LANG + "preview"), button -> preview())
            .pos(left + 232, top + 176).size(126, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawCenteredString(this.font, this.title, this.width / 2,
            top + 12, TEXT);
        graphics.drawString(this.font, Component.translatable(LANG + "id"),
            left + 18, top + 34, TEXT, false);
        axisRow(graphics, left, top + 80, Component.translatable(LANG + "offset"));
        axisRow(graphics, left, top + 125, Component.translatable(LANG + "size"));
        graphics.drawCenteredString(this.font,
            Component.translatable(LANG + "range_note",
                CargoLocatorBlockEntity.MAX_RANGE), this.width / 2,
            top + 214, MUTED);
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }

    private void axisRow(GuiGraphics graphics, int left, int y, Component label) {
        graphics.drawString(this.font, label, left + 18, y, TEXT, false);
        graphics.drawString(this.font, "X", left + 46, y + 18, TEXT, false);
        graphics.drawString(this.font, "Y", left + 172, y + 18, TEXT, false);
        graphics.drawString(this.font, "Z", left + 298, y + 18, TEXT, false);
    }

    private void renderWidgets(GuiGraphics graphics, int mouseX, int mouseY,
                               float partialTick) {
        this.renderables.forEach(renderable ->
            renderable.render(graphics, mouseX, mouseY, partialTick));
    }

    private EditBox number(int x, int y, int value, boolean signed) {
        EditBox box = new EditBox(this.font, x, y, 82, 20, Component.empty());
        box.setMaxLength(signed ? 4 : 2);
        box.setFilter(text -> text.isEmpty()
            || text.matches(signed ? "-?\\d{0,3}" : "\\d{0,2}"));
        box.setValue(String.valueOf(value));
        return addRenderableWidget(box);
    }

    private void preview() {
        if (this.minecraft == null || this.minecraft.level == null) return;
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.pos)) {
            ShipSensorRangePreview.clear();
        } else {
            Config config = config();
            ShipSensorRangePreview.show(this.minecraft.level, this.pos,
                config.offsetX, config.offsetY, config.offsetZ, config.widthX,
                config.widthY, config.widthZ);
        }
        this.previewButton.setMessage(Component.translatable(
            ShipSensorRangePreview.isActive(this.minecraft.level, this.pos)
                ? LANG + "hide_preview" : LANG + "preview"));
    }

    private void save() {
        Config config = config();
        if (config.toString().equals(this.lastSent)) return;
        this.lastSent = config.toString();
        PacketDistributor.sendToServer(new UpdateCargoLocatorConfigPacket(
            this.pos, config.offsetX, config.offsetY, config.offsetZ,
            config.widthX, config.widthY, config.widthZ));
    }

    private Config config() {
        return new Config(parse(this.offsetX, this.initial[0], -64, 64),
            parse(this.offsetY, this.initial[1], -64, 64),
            parse(this.offsetZ, this.initial[2], -64, 64),
            parse(this.widthX, this.initial[3], 1, 32),
            parse(this.widthY, this.initial[4], 1, 32),
            parse(this.widthZ, this.initial[5], 1, 32));
    }

    private static int parse(EditBox box, int fallback, int min, int max) {
        try {
            return Math.clamp(Integer.parseInt(box.getValue()), min, max);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (List.of(this.offsetX, this.offsetY, this.offsetZ, this.widthX,
            this.widthY, this.widthZ).stream().anyMatch(EditBox::isFocused)
            && this.minecraft != null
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

    @Override public boolean isPauseScreen() { return false; }

    private record Config(int offsetX, int offsetY, int offsetZ,
                          int widthX, int widthY, int widthZ) { }
}
