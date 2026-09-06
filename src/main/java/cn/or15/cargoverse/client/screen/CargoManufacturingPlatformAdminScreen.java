package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.locator.CargoLocatorId;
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

/** Administrator binding panel for the manufacturing platform. */
public final class CargoManufacturingPlatformAdminScreen extends Screen {
    private static final String LANG =
        "screen.cargoverse.cargo_manufacturing_platform_admin.";
    private static final int PANEL_WIDTH = 430;
    private static final int PANEL_HEIGHT = 176;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFF9D927F;
    private final BlockPos pos;
    private final String initialTradePointId;
    private final String initialSpawnPointId;
    private EditBox tradePoint;
    private EditBox spawnPoint;
    private String lastSent = "";

    public CargoManufacturingPlatformAdminScreen(BlockPos pos,
                                                  String tradePointId,
                                                  String spawnPointId) {
        super(Component.translatable(LANG + "title"));
        this.pos = pos.immutable();
        this.initialTradePointId = TradePointIds.effective(tradePointId);
        this.initialSpawnPointId = spawnPointId == null ? "" : spawnPointId;
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePoint = field(left + 18, top + 47,
            this.initialTradePointId, TradePointIds.MAX_LENGTH);
        this.spawnPoint = field(left + 18, top + 92,
            this.initialSpawnPointId, CargoLocatorId.MAX_LENGTH);
        addRenderableWidget(Button.builder(Component.translatable(LANG + "save"),
            button -> save()).pos(left + 152, top + 128).size(126, 20).build());
    }

    private EditBox field(int x, int y, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, PANEL_WIDTH - 36, 20,
            Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value);
        return addRenderableWidget(box);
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
        graphics.drawString(this.font, Component.translatable(LANG + "trade_point"),
            left + 18, top + 34, TEXT, false);
        graphics.drawString(this.font, Component.translatable(LANG + "spawn_point"),
            left + 18, top + 79, TEXT, false);
        graphics.drawCenteredString(this.font,
            Component.translatable(LANG + "spawn_point_note"),
            this.width / 2, top + 156, MUTED);
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }

    private void renderWidgets(GuiGraphics graphics, int mouseX, int mouseY,
                               float partialTick) {
        this.renderables.forEach(renderable ->
            renderable.render(graphics, mouseX, mouseY, partialTick));
    }

    private void save() {
        String tradePointId = TradePointIds.normalize(this.tradePoint == null
            ? this.initialTradePointId : this.tradePoint.getValue());
        String spawnPointId = this.spawnPoint == null
            ? this.initialSpawnPointId : this.spawnPoint.getValue().trim();
        String signature = tradePointId + '\n' + spawnPointId;
        if (signature.equals(this.lastSent)) return;
        this.lastSent = signature;
        PacketDistributor.sendToServer(
            new UpdateCargoManufacturingPlatformConfigPacket(this.pos,
                tradePointId, spawnPointId));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (List.of(this.tradePoint, this.spawnPoint).stream()
            .anyMatch(EditBox::isFocused) && this.minecraft != null
            && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) { onClose(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public void removed() { save(); super.removed(); }
    @Override public boolean isPauseScreen() { return false; }
}
