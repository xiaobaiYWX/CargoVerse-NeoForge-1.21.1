package cn.or15.cargoverse.system;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;

/**
 * CargoVerse 的一级业务系统入口。
 *
 * <p>注册 ID、存档格式与资源路径仍由原有注册表和数据层负责；此处只负责明确
 * 业务归属，并将模组主类从各领域的具体监听器中解耦。</p>
 */
public final class CargoVerseSystems {
    public static void registerGameEvents(IEventBus gameBus) {
        cn.or15.cargoverse.worldui.slider.WorldUiSliderSessionService.registerGameEvents(gameBus);
        cn.or15.cargoverse.worldui.action.WorldUiInteractionService.registerGameEvents(gameBus);
        // 交互保护先于连接工具注册，保持绑定操作的既有事件顺序。
        CargoSystem.registerGameEvents(gameBus);
        PlayerProfileSystem.registerGameEvents(gameBus);
        PlayerTradePointSystem.registerGameEvents(gameBus);
        MainTradePointSystem.registerGameEvents(gameBus);
        VehicleInstrumentSystem.registerGameEvents(gameBus);
    }

    public static void tick(MinecraftServer server) {
        MainTradePointSystem.tick(server);
        CargoSystem.tick(server);
        PlayerProfileSystem.tick(server);
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        MainTradePointSystem.addCreativeItems(output);
        PlayerTradePointSystem.addCreativeItems(output);
        CargoSystem.addCreativeItems(output);
        PlayerProfileSystem.addCreativeItems(output);
        VehicleInstrumentSystem.addCreativeItems(output);
    }

    private CargoVerseSystems() {
    }
}
