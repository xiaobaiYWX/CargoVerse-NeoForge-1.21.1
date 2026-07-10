package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.menu.TradePointTerminalMenu;
import cn.or15.vstrade.network.UpdateTradePointTerminalConfigPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

public class TradePointTerminalScreen extends AbstractContainerScreen<TradePointTerminalMenu> {
    private static final int WIDTH = 300;
    private static final int HEIGHT = 180;
    private static final int TEXT_X = 18;
    private static final int INPUT_X = 128;
    private static final int INPUT_W = 150;
    private static final int INPUT_H = 18;

    private EditBox tradePointIdBox;
    private EditBox definitionIdBox;
    private Component feedback = Component.empty();

    public TradePointTerminalScreen(TradePointTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        if (!this.menu.isAdminMode()) {
            return;
        }
        this.tradePointIdBox = new EditBox(this.font, this.leftPos + INPUT_X, this.topPos + 78, INPUT_W, INPUT_H, Component.translatable("screen.cargoverse.trade_point.tradePointId"));
        this.tradePointIdBox.setMaxLength(64);
        this.tradePointIdBox.setValue(this.menu.getTradePointId());
        this.addRenderableWidget(this.tradePointIdBox);

        this.definitionIdBox = new EditBox(this.font, this.leftPos + INPUT_X, this.topPos + 104, INPUT_W, INPUT_H, Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setMaxLength(256);
        this.definitionIdBox.setValue(this.menu.getTradePointDefinitionId());
        this.addRenderableWidget(this.definitionIdBox);

        this.addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.trade_point.save"), button -> save())
            .bounds(this.leftPos + INPUT_X, this.topPos + 132, INPUT_W, 20)
            .build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawCaroversePanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, TEXT_X, 14, 0xFFEBD8B5, false);
        drawLabel(graphics, "screen.cargoverse.trade_point.instance_id", shortId(this.menu.getInstanceId()), 34, 0xFFD8D8D8);
        drawLabel(graphics, "screen.cargoverse.trade_point.prosperity", String.valueOf(this.menu.getProsperityLevel()), 52, 0xFFE6D65A);
        drawLabel(graphics, "screen.cargoverse.trade_point.activity", String.format(Locale.ROOT, "%.2f", this.menu.getActivity()), 66, 0xFF87D37C);

        if (this.menu.isAdminMode()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.tradePointId"), TEXT_X, 83, 0xFFEBD8B5, false);
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.definition_id"), TEXT_X, 109, 0xFFEBD8B5, false);
            graphics.drawString(this.font, this.feedback, INPUT_X, 158, 0xFF87D37C, false);
        } else {
            drawLabel(graphics, "screen.cargoverse.trade_point.tradePointId", this.menu.getTradePointId(), 86, 0xFFD8D8D8);
            drawLabel(graphics, "screen.cargoverse.trade_point.definition_id", this.menu.getTradePointDefinitionId(), 104, 0xFFD8D8D8);
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.read_only").withStyle(ChatFormatting.GRAY), TEXT_X, 136, 0xFFA0A0A0, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 && this.menu.isAdminMode()) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void save() {
        if (this.tradePointIdBox == null || this.definitionIdBox == null) {
            return;
        }
        PacketDistributor.sendToServer(new UpdateTradePointTerminalConfigPacket(
            this.menu.getBlockPos(),
            this.tradePointIdBox.getValue(),
            this.definitionIdBox.getValue()
        ));
        this.feedback = Component.translatable("screen.cargoverse.trade_point.saved");
    }

    private void drawLabel(GuiGraphics graphics, String key, String value, int y, int color) {
        Component text = Component.translatable(key).append(Component.literal(": " + value));
        graphics.drawString(this.font, text, TEXT_X, y, color, false);
    }

    private static String shortId(String value) {
        if (value == null || value.length() <= 8) {
            return value == null ? "" : value;
        }
        return value.substring(0, 8);
    }
}
