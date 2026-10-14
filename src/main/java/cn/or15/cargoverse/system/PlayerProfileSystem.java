package cn.or15.cargoverse.system;

import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSync;
import cn.or15.cargoverse.trademap.marker.TradeMapStructureDiscovery;
import cn.or15.cargoverse.trademap.marker.TradeMapStructureMarkerRules;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;

/** 玩家档案系统：航运手册、贸易地图、许可证和玩家长期进度。 */
public final class PlayerProfileSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        gameBus.addListener(cn.or15.cargoverse.navigation.PlayerNavigationService::onLogin);
        gameBus.addListener(cn.or15.cargoverse.navigation.PlayerNavigationService::onLogout);
        gameBus.addListener(cn.or15.cargoverse.navigation.PlayerNavigationService::onDimensionChange);
        gameBus.addListener(
            PlayerProfileDefinitionReloadListener::onAddReloadListeners);
        gameBus.addListener(
            TradeMapStructureMarkerRules::onAddReloadListeners);
        gameBus.addListener(TradeMapStructureDiscovery::onPlayerLoggedOut);
        gameBus.addListener(TradeMapSharedMarkerSync::onPlayerLoggedIn);
        gameBus.addListener(
            TradeMapSharedMarkerSync::onPlayerChangedDimension);
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(ModItems.PLAYER_SHIPPING_PROFILE.get());
        output.accept(ModItems.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get());
    }

    public static void tick(MinecraftServer server) {
        TradeMapStructureDiscovery.tick(server);
    }

    private PlayerProfileSystem() {
    }
}
