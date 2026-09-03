package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.UpdateCargoManufacturingPlatformConfigPacket;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Administrator configuration panel for the large manufacturing platform. */
public final class CargoManufacturingPlatformAdminScreen extends Screen {
    private static final String LANG =
        "screen.cargoverse.cargo_manufacturing_platform_admin.";
    private static final int PANEL_WIDTH = 390;
    private static final int PANEL_HEIGHT = 178;
    private static final int FIELD_HEIGHT = 20;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED_TEXT = 0xFF9D927F;
    private final BlockPos blockPos;
    private final String initialTradePointId;
    private final int initialOffsetX;
    private final int initialOffsetY;
    private final int initialOffsetZ;
    private EditBox tradePointIdBox;
    private EditBox offsetXBox;
    private EditBox offsetYBox;
    private EditBox offsetZBox;
    private String lastSentConfig = "";

    public CargoManufacturingPlatformAdminScreen(BlockPos blockPos,
                                                   String tradePointId,
                                                   int offsetX, int offsetY,
                                                   int offsetZ) {
        super(Component.translatable(LANG + "title"));
        this.blockPos = blockPos.immutable();
        this.initialTradePointId = TradePointIds.effective(tradePointId);
        this.initialOffsetX = offsetX;
        this.initialOffsetY = offsetY;
        this.initialOffsetZ = offsetZ;
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePointIdBox = field(left + 18, top + 47,
            PANEL_WIDTH - 36, this.initialTradePointId,
            TradePointIds.MAX_LENGTH, false);
        this.offsetXBox = numericField(left + 52, top + 92,
            this.initialOffsetX);
        this.offsetYBox = numericField(left + 166, top + 92,
            this.initialOffsetY);
        this.offsetZBox = numericField(left + 280, top + 92,
            this.initialOffsetZ);
        addRenderableWidget(Button.builder(
                Component.translatable(LANG + "save"), button -> save())
            .pos(left + 132, top + 128).size(126, 20).build());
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
        graphics.drawString(this.font,
            Component.translatable(LANG + "trade_point"), left + 18,
            top + 34, TEXT, false);
        graphics.drawString(this.font,
            Component.translatable(LANG + "spawn_offset"), left + 18,
            top + 79, TEXT, false);
        graphics.drawString(this.font, "X", left + 38, top + 97, TEXT, false);
        graphics.drawString(this.font, "Y", left + 152, top + 97, TEXT, false);
        graphics.drawString(this.font, "Z", left + 266, top + 97, TEXT, false);
        graphics.drawCenteredString(this.font,
            Component.translatable(LANG + "auto_save"), this.width / 2,
            top + 158, MUTED_TEXT);
        super.render(graphics, mouseX, mouseY, partialTick);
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
                || text.matches(signed ? "-?\\d{0,3}" : "\\d{0,3}"));
        }
        return addRenderableWidget(box);
    }

    private EditBox numericField(int x, int y, int value) {
        return field(x, y, 76, String.valueOf(value), 4, true);
    }

    private boolean isEditing() {
        return List.of(this.tradePointIdBox, this.offsetXBox,
            this.offsetYBox, this.offsetZBox).stream().anyMatch(EditBox::isFocused);
    }

    private void save() {
        Config config = currentConfig();
        String signature = config.toString();
        if (signature.equals(this.lastSentConfig)) return;
        this.lastSentConfig = signature;
        PacketDistributor.sendToServer(
            new UpdateCargoManufacturingPlatformConfigPacket(this.blockPos,
                config.tradePointId, config.offsetX, config.offsetY,
                config.offsetZ));
    }

    private Config currentConfig() {
        return new Config(TradePointIds.normalize(this.tradePointIdBox == null
            ? this.initialTradePointId : this.tradePointIdBox.getValue()),
            parse(this.offsetXBox, this.initialOffsetX),
            parse(this.offsetYBox, this.initialOffsetY),
            parse(this.offsetZBox, this.initialOffsetZ));
    }

    private static int parse(EditBox box, int fallback) {
        try {
            return Math.max(-64, Math.min(64, Integer.parseInt(box.getValue())));
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private record Config(String tradePointId, int offsetX, int offsetY,
                          int offsetZ) {
    }
}
