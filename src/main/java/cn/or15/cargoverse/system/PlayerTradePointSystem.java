package cn.or15.cargoverse.system;

import cn.or15.cargoverse.playertrade.PlayerTradeTerminalProtectionHandler;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;

/** 玩家贸易点系统：私人贸易点核心、管理终端、公共终端与装卸区域。 */
public final class PlayerTradePointSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        gameBus.register(PlayerTradeTerminalProtectionHandler.class);
        gameBus.register(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEvents.class);
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(ModItems.PLAYER_TRADE_POINT.get());
        output.accept(ModItems.PLAYER_TRADE_LOGISTICS_TUNNEL.get());
        output.accept(ModItems.PLAYER_TRADE_INVENTORY_TERMINAL.get());
        output.accept(ModItems.PLAYER_CONTAINER_LOADER.get());
        output.accept(ModItems.PLAYER_CARGO_UNLOADER.get());
        output.accept(ModItems.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        output.accept(ModItems.PLAYER_LOADING_AREA_MARKER.get());
        output.accept(ModItems.PLAYER_TRADE_VAULT_RECEIVER.get());
        output.accept(ModItems.PLAYER_UNLOADING_AREA_MARKER.get());
        output.accept(ModItems.PLAYER_MANAGEMENT_AREA_MARKER.get());
        output.accept(ModItems.PLAYER_BIO_PACKER.get());
        output.accept(ModItems.PLAYER_BIOLOGICAL_AREA_MARKER.get());
    }

    private PlayerTradePointSystem() {
    }
}
