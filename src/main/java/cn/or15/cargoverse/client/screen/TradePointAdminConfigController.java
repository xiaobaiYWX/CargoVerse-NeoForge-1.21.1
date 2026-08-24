package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.UpdateTradePointTerminalConfigPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.Consumer;

final class TradePointAdminConfigController {
    private static final int INPUT_WIDTH = 154;
    private final BlockPos blockPos;
    private final String tradePointId;
    private final boolean adminMode;
    private EditBox definitionIdBox;
    private Component feedback = Component.empty();

    TradePointAdminConfigController(BlockPos blockPos, String tradePointId, boolean adminMode) {
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.adminMode = adminMode;
    }

    void init(Font font, int left, int top, Consumer<AbstractWidget> addWidget) {
        if (!this.adminMode) return;
        this.definitionIdBox = new EditBox(font, left + 374,
            top + TradePointScreenLayout.FOOTER_Y - 4, INPUT_WIDTH, 18,
            Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setMaxLength(256);
        this.definitionIdBox.setHint(Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setValue("");
        addWidget.accept(this.definitionIdBox);
        addWidget.accept(Button.builder(Component.translatable("screen.cargoverse.trade_point.save"), button -> save())
            .bounds(left + 536, top + TradePointScreenLayout.FOOTER_Y - 5, 64, 20).build());
    }

    boolean keyPressed(int keyCode) {
        if (keyCode != 257 || !this.adminMode) return false;
        save();
        return true;
    }

    boolean mouseClicked(double mouseX, double mouseY, int left, int top, Font font) {
        if (mouseX < left + TradePointScreenLayout.INPUT_X + 86
            || mouseX > left + TradePointScreenLayout.INPUT_X + 86 + Math.min(180, font.width(this.tradePointId))
            || mouseY < top + TradePointScreenLayout.FOOTER_Y
            || mouseY > top + TradePointScreenLayout.FOOTER_Y + font.lineHeight) return false;
        if (this.tradePointId.isBlank()) return true;
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.keyboardHandler.setClipboard(this.tradePointId);
        this.feedback = Component.translatable("screen.cargoverse.trade_point.copied");
        return true;
    }

    void renderFooter(GuiGraphics graphics, Font font) {
        int footerY = TradePointScreenLayout.FOOTER_Y;
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.trade_point.tradePointId"),
            TradePointScreenLayout.INPUT_X + TradePointScreenLayout.PANEL_INSET, footerY, 0xFFEBD8B5, false);
        CargoCompactText.draw(graphics, font, trim(font, Component.literal(this.tradePointId), 180),
            TradePointScreenLayout.INPUT_X + 86, footerY, 0xFFFFFFFF, false);
        if (!this.adminMode) {
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.trade_point.read_only")
                .withStyle(ChatFormatting.GRAY), 374, footerY, 0xFFA0A0A0, false);
        }
        if (!this.feedback.getString().isBlank()) {
            Component trimmed = trim(font, this.feedback, 72);
            CargoCompactText.draw(graphics, font, trimmed, 602 - CargoCompactText.width(font, trimmed), footerY - 14, 0xFF87D37C, false);
        }
    }

    private void save() {
        if (this.definitionIdBox == null) return;
        PacketDistributor.sendToServer(new UpdateTradePointTerminalConfigPacket(
            this.blockPos, this.definitionIdBox.getValue()));
        this.feedback = Component.translatable("screen.cargoverse.trade_point.saved");
    }

    private static Component trim(Font font, Component text, int width) {
        return CargoCompactText.trim(font, text, width);
    }
}
