package cn.or15.vstrade;

import cn.or15.vstrade.cargo.CargoAffixReloadListener;
import cn.or15.vstrade.cargo.CargoAffixTicker;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.item.CargoInfoInteractionHandler;
import cn.or15.vstrade.network.VsBridgeNetwork;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.registry.ModBlocks;
import cn.or15.vstrade.registry.ModCreativeTabs;
import cn.or15.vstrade.registry.ModItems;
import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.trade.MarketEconomyConfigReloadListener;
import cn.or15.vstrade.trade.TradeBuyTemplateReloadListener;
import cn.or15.vstrade.trade.TradeSellTemplateReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VsKubeBridgeMod.MOD_ID)
public class VsKubeBridgeMod {
    public static final String MOD_ID = "vs_trade";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public VsKubeBridgeMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, VsBridgeConfig.SPEC);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        modBus.addListener(VsBridgeNetwork::register);
        NeoForge.EVENT_BUS.addListener(CargoAffixReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(CargoDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(TradeSellTemplateReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(TradeBuyTemplateReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(MarketEconomyConfigReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
        NeoForge.EVENT_BUS.register(CargoInfoInteractionHandler.class);
        if (ModList.get().isLoaded("ftbquests")) {
            SkylandTaskTypes.init();
            LOGGER.info("[VS-KUBE-BRIDGE] FTB Quests integration enabled");
        }
        LOGGER.info("[VS-KUBE-BRIDGE] Standalone cargo trading module bootstrap");
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        CargoAffixTicker.tick(event.getServer());
    }
}

