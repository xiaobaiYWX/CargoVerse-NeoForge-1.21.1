package cn.or15.vstrade;

import cn.or15.vstrade.cargo.CargoAffixReloadListener;
import cn.or15.vstrade.connector.ConnectorConfigReloadListener;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.network.VsBridgeNetwork;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.registry.ModBlocks;
import cn.or15.vstrade.registry.ModCreativeTabs;
import cn.or15.vstrade.registry.ModItems;
import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.registry.ModStructurePieceTypes;
import cn.or15.vstrade.registry.ModStructureTypes;
import cn.or15.vstrade.registry.VsTradeValkyrien;
import cn.or15.vstrade.ship.ShipPresetReloadListener;
import cn.or15.vstrade.trade.MarketEconomyConfigReloadListener;
import cn.or15.vstrade.trade.TradeBuyTemplateReloadListener;
import cn.or15.vstrade.trade.TradeSellTemplateReloadListener;
import cn.or15.vstrade.worldgen.skyland.ModPlacements;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VsKubeBridgeMod.MOD_ID)
public class VsKubeBridgeMod {
    public static final String MOD_ID = "vs_trade";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public VsKubeBridgeMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, VsBridgeConfig.SPEC);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModStructureTypes.STRUCTURE_TYPES.register(modBus);
        ModStructurePieceTypes.STRUCTURE_PIECE_TYPES.register(modBus);
        ModPlacements.PLACEMENTS.register(modBus);
        VsTradeValkyrien.init();
        VsBridgeNetwork.register();
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(CargoAffixReloadListener::onAddReloadListeners);
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(ShipPresetReloadListener::onAddReloadListeners);
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(TradeSellTemplateReloadListener::onAddReloadListeners);
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(TradeBuyTemplateReloadListener::onAddReloadListeners);
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(MarketEconomyConfigReloadListener::onAddReloadListeners);
        net.neoforged.neoforge.common.MinecraftForge.EVENT_BUS.addListener(ConnectorConfigReloadListener::onAddReloadListeners);
        if (ModList.get().isLoaded("ftbquests")) {
            SkylandTaskTypes.init();
            LOGGER.info("[VS-KUBE-BRIDGE] FTB Quests integration enabled");
        }
        LOGGER.info("[VS-KUBE-BRIDGE] Standalone cargo trading module bootstrap");
    }
}

