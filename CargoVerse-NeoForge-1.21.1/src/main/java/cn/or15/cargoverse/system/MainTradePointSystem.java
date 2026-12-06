package cn.or15.cargoverse.system;

import cn.or15.cargoverse.trade.NaturalTradePointBindingInteractionHandler;
import net.neoforged.bus.api.IEventBus;

/** 主要贸易点系统：普通终端、自然贸易点功能方块及其经济交互。 */
public final class MainTradePointSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        gameBus.register(NaturalTradePointBindingInteractionHandler.class);
    }

    private MainTradePointSystem() {
    }
}
