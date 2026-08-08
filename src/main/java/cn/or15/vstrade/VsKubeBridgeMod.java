package cn.or15.vstrade;

import cn.or15.vstrade.cargo.CargoAffixScheduler;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoProtectionHandler;
import cn.or15.vstrade.cargo.CargoVisualEffects;
import cn.or15.vstrade.cargo.CargoValueConstantsReloadListener;
import cn.or15.vstrade.block.DecalInteractionHandler;
import cn.or15.vstrade.block.CargoDockingConnectorInteractionHandler;
import cn.or15.vstrade.block.CargoRailPlacementInteractionHandler;
import cn.or15.vstrade.command.CaroverseCommands;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.currency.CurrencyDefinitionReloadListener;
import cn.or15.vstrade.compat.FtbQuestCompat;
import cn.or15.vstrade.maintenance.SavedDataCleanupManager;
import cn.or15.vstrade.network.VsBridgeNetwork;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.registry.ModBlocks;
import cn.or15.vstrade.registry.ModCreativeTabs;
import cn.or15.vstrade.registry.ModItems;
import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.shop.ShopDefinitionReloadListener;
import cn.or15.vstrade.trade.ShippingStatsConfigReloadListener;
import cn.or15.vstrade.trade.TradePointDefinitionReloadListener;
import cn.or15.vstrade.trade.TradePointStructureBindingReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VsKubeBridgeMod.MOD_ID)
public class VsKubeBridgeMod {
    public static final String MOD_ID = "cargoverse";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public VsKubeBridgeMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, VsBridgeConfig.SPEC);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        modBus.addListener(VsBridgeNetwork::register);
        NeoForge.EVENT_BUS.addListener(CargoValueConstantsReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(CargoDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(TradePointDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(TradePointStructureBindingReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(ShippingStatsConfigReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(ShopDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(CurrencyDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(CaroverseCommands::register);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(DecalInteractionHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.register(CargoDockingConnectorInteractionHandler.class);
        NeoForge.EVENT_BUS.register(CargoRailPlacementInteractionHandler.class);
        NeoForge.EVENT_BUS.register(CargoProtectionHandler.class);
        if (FtbQuestCompat.initialize()) {
            LOGGER.info("[Caroverse] FTB Quests integration enabled");
        }
        LOGGER.info("[Caroverse] Cargo trading module bootstrap");
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        CargoAffixScheduler.tick(event.getServer());
        CargoVisualEffects.tick(event.getServer());
        SavedDataCleanupManager.tick(event.getServer());
    }
}


