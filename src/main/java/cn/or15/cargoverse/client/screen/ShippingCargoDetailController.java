package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.cargo.CargoMassFormatter;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import cn.or15.cargoverse.network.TriggerShippingTerminalDeletePacket;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

final class ShippingCargoDetailController {
    private final ShippingTerminalMenu menu;
    private final ShippingCargoListPanel cargoList;
    private Button deleteButton;
    private String feedback = "";
    private boolean feedbackSuccess = true;
    private long pendingDeleteId = -1;

    ShippingCargoDetailController(ShippingTerminalMenu menu, ShippingCargoListPanel cargoList) {
        this.menu = menu;
        this.cargoList = cargoList;
    }

    void bindDeleteButton(Button button) { this.deleteButton = button; updateButton(); }

    void deleteSelected() {
        ShippingTerminalMenu.CargoEntry selected = cargoList.selectedEntry();
        if (selected == null) { updateButton(); return; }
        pendingDeleteId = selected.cargoBoxId();
        feedback = text("feedback.delete_processing");
        feedbackSuccess = true;
        PacketDistributor.sendToServer(new TriggerShippingTerminalDeletePacket(menu.getBlockPos(), selected.cargoBoxId()));
    }

    void setFeedback(String message, boolean success) {
        feedback = message == null ? "" : message.trim();
        feedbackSuccess = success;
        if (success && pendingDeleteId > 0) cargoList.remove(pendingDeleteId);
        pendingDeleteId = -1;
        updateButton();
    }

    void selectionChanged() { updateButton(); }

    void render(GuiGraphics graphics, Font font) {
        renderDetails(graphics, font, cargoList.selectedEntry());
        if (feedback.isBlank()) return;
        int lines = 0;
        for (FormattedCharSequence line : CargoCompactText.split(font, Component.literal(feedback), ShippingTerminalLayout.INFO_W - 6)) {
            CargoCompactText.draw(graphics, font, line, ShippingTerminalLayout.INFO_X + 3, 218, feedbackSuccess ? 0x8ED081 : 0xFF8A8A, false);
            if (++lines >= 1) break;
        }
    }

    private void renderDetails(GuiGraphics graphics, Font font, ShippingTerminalMenu.CargoEntry selected) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(ShippingTerminalLayout.INFO_X,
            ShippingTerminalLayout.INFO_Y, ShippingTerminalLayout.INFO_W, ShippingTerminalLayout.INFO_H, 5, 8);
        if (selected == null) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        CargoDisplayInfo info = ShippingCargoListPanel.displayInfo(selected);
        List<String> lines = new ArrayList<>();
        lines.add(text("info.name", info.title()));
        lines.add(text("info.definition", info.cargoDefinitionId()));
        lines.add(text("info.level", info.cargoLevel()));
        lines.add(text("info.cargo_units", info.cargoUnits()));
        lines.add(text("info.type", cargoTypeName(info.cargoType())));
        lines.add(text("info.weight", CargoMassFormatter.format(info.mass())));
        if (info.hasIntegrity()) lines.add(text("info.integrity", Math.round(info.integrityRatio() * 100.0D)));
        lines.add(text("info.purchase_price", ShippingCargoListPanel.priceText(info)));
        lines.add(text("info.license_experience", info.expectedLicenseExperience()));
        int y = area.y();
        for (String line : lines) {
            CargoCompactText.draw(graphics, font, trim(font, line, area.width()), area.x(), y, 0xE8E8E8, false);
            y += 11;
            if (y > area.y() + area.height() - 9) break;
        }
    }

    private void updateButton() {
        if (deleteButton == null) return;
        ShippingTerminalMenu.CargoEntry selected = cargoList.selectedEntry();
        deleteButton.active = selected != null;
        deleteButton.setMessage(tr(selected != null && "invalid".equalsIgnoreCase(selected.status()) ? "button.delete_cargo_no_refund" : "button.delete_cargo"));
    }

    private static String trim(Font font, String value, int width) { return CargoCompactText.trim(font, value, width); }
    private static String cargoTypeName(String type) { String safe = type == null ? "" : type.trim(); return safe.isBlank() ? "-" : Component.translatable(CargoType.translationKey(safe)).getString(); }
    private static Component tr(String key, Object... args) { return Component.translatable("screen.cargoverse.shipping_terminal." + key, args); }
    private static String text(String key, Object... args) { return tr(key, args).getString(); }
}
