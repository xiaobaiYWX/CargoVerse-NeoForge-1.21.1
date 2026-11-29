package cn.or15.cargoverse.system;

import cn.or15.cargoverse.playertrade.PlayerTradeTerminalProtectionHandler;
import net.neoforged.bus.api.IEventBus;

/** 玩家贸易点系统：私人贸易点核心、管理终端、公共终端与装卸区域。 */
public final class PlayerTradePointSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        gameBus.register(PlayerTradeTerminalProtectionHandler.class);
        gameBus.register(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEvents.class);
    }

    private PlayerTradePointSystem() {
    }
}
