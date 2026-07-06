package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.network.TerminalFeedbackPacket;
import net.minecraft.client.Minecraft;

public final class TerminalFeedbackClient {
    private TerminalFeedbackClient() {
    }

    public static void handle(String terminal, boolean success, String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CargoSpawnerScreen screen && TerminalFeedbackPacket.BUY_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof ShipIdentifierScreen screen && TerminalFeedbackPacket.SELL_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof ShippingTerminalScreen screen && TerminalFeedbackPacket.SHIPPING_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        } else if (minecraft.screen instanceof ShopTerminalScreen screen && TerminalFeedbackPacket.SHOP_TERMINAL.equals(terminal)) {
            screen.setFeedback(message, success);
        }
    }
}
