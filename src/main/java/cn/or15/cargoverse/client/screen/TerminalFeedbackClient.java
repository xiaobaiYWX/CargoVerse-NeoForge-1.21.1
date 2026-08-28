package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.TerminalFeedbackPacket;
import net.minecraft.client.Minecraft;

public final class TerminalFeedbackClient {
    private TerminalFeedbackClient() {
    }

    public static void handle(String terminal, boolean success, String message, int transferredUnits) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof ShipIdentifierScreen screen && TerminalFeedbackPacket.SELL_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof ShippingTerminalScreen screen && TerminalFeedbackPacket.SHIPPING_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof ShopTerminalScreen screen && TerminalFeedbackPacket.SHOP_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof CargoHandlingTerminalScreen screen
            && TerminalFeedbackPacket.CARGO_HANDLING_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success, transferredUnits);
        } else if (minecraft.screen instanceof CargoLoadingTerminalScreen screen
            && TerminalFeedbackPacket.CARGO_LOADING_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success, transferredUnits);
        }
    }
}
