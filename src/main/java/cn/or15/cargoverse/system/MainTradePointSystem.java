package cn.or15.cargoverse.system;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.terminalconnection.TerminalConnectionInteractionHandler;
import cn.or15.cargoverse.terminalconnection.TerminalConnectionSessionService;
import cn.or15.cargoverse.trade.CargoManufacturingOrderService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;

/** 主要贸易点系统：普通终端、自然贸易点功能方块及其经济交互。 */
public final class MainTradePointSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        // 连接工具同时服务普通贸易点与玩家贸易点，由主要贸易点系统统一托管。
        gameBus.register(TerminalConnectionInteractionHandler.class);
        gameBus.addListener(TerminalConnectionSessionService::onPlayerLoggedOut);
        gameBus.addListener(
            TerminalConnectionSessionService::onPlayerChangedDimension);
        gameBus.addListener((PlayerLoggedOutEvent event) ->
            CargoManufacturingOrderService.clearPlayerSession(event));
        gameBus.addListener((PlayerChangedDimensionEvent event) ->
            CargoManufacturingOrderService.clearPlayerSession(event));
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(ModItems.TERMINAL_CONNECTION_TOOL.get());
        output.accept(ModItems.TRADE_POINT_INFORMATION_CABINET.get());
        output.accept(ModItems.WAREHOUSE_INPUT_INFORMATION_CABINET.get());
        output.accept(ModItems.WAREHOUSE_OUTPUT_INFORMATION_CABINET.get());
        output.accept(ModItems.CONTAINER_LOADER.get());
        output.accept(ModItems.CARGO_UNLOADER.get());
        output.accept(ModItems.CARGO_MANUFACTURING_PLATFORM.get());
        output.accept(ModItems.CONTAINER_LOADING_POINT.get());
        output.accept(ModItems.CONTAINER_UNLOADING_POINT.get());
        output.accept(ModItems.CONTAINER_SPAWN_POINT.get());
        output.accept(ModItems.ITEM_VENDING_MACHINE.get());
        output.accept(ModItems.FOUNDATION_EXTENSION_MARKER.get());
        output.accept(ModItems.FOUNDATION_FILL_MARKER.get());
        output.accept(ModItems.VOID_SETTLEMENT_UNIT.get());
        ItemStack fullSettlementUnit = new ItemStack(
            ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(fullSettlementUnit,
            VoidSettlementUnitItem.MAX_BALANCE);
        output.accept(fullSettlementUnit);
    }

    public static void tick(MinecraftServer server) {
        TerminalConnectionSessionService.tick(server);
    }

    private MainTradePointSystem() {
    }
}
