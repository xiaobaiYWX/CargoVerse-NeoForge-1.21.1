package cn.or15.cargoverse;

import cn.or15.cargoverse.cargo.CargoAffixScheduler;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoProtectionHandler;
import cn.or15.cargoverse.cargo.CargoVisualEffects;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.block.DecalInteractionHandler;
import cn.or15.cargoverse.block.CargoDockingConnectorInteractionHandler;
import cn.or15.cargoverse.block.CargoRailPlacementInteractionHandler;
import cn.or15.cargoverse.command.CargoVerseCommands;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.compat.FtbQuestCompat;
import cn.or15.cargoverse.maintenance.SavedDataCleanupManager;
import cn.or15.cargoverse.maintenance.CargoAssetMaintenance;
import cn.or15.cargoverse.network.CargoVerseNetwork;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModCapabilities;
import cn.or15.cargoverse.registry.ModCreativeTabs;
import cn.or15.cargoverse.registry.ModDataComponents;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.registry.ModParticles;
import cn.or15.cargoverse.trademap.marker.TradeMapStructureDiscovery;
import cn.or15.cargoverse.trademap.marker.TradeMapStructureMarkerRules;
import cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSync;
import cn.or15.cargoverse.worldui.WorldUiBootstrap;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSessionService;
import cn.or15.cargoverse.playertrade.PlayerTradePointConnectorInteractionHandler;
import cn.or15.cargoverse.playertrade.PlayerTradePointConnectorSessionService;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.simibubi.create.api.stress.BlockStressValues;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(CargoVerseMod.MOD_ID)
public class CargoVerseMod {
    public static final String MOD_ID = "cargoverse";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public CargoVerseMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, CargoVerseConfig.SPEC);
        ModDataComponents.DATA_COMPONENT_TYPES.register(modBus);
        ModFluids.FLUID_TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModParticles.PARTICLE_TYPES.register(modBus);
        modBus.addListener(ModCapabilities::register);
        modBus.addListener(CargoVerseNetwork::register);
        modBus.addListener(this::commonSetup);
        NeoForge.EVENT_BUS.addListener(CargoDataReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(cn.or15.cargoverse.cargo.data.CargoGoodCatalogSync::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(TradeMapStructureMarkerRules::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(PlayerProfileDefinitionReloadListener::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(CargoVerseCommands::register);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(TradeMapStructureDiscovery::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(TradeMapSharedMarkerSync::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(CargoAssetMaintenance::onLogin);
        NeoForge.EVENT_BUS.addListener(CargoAssetMaintenance::onLogout);
        NeoForge.EVENT_BUS.addListener(TradeMapSharedMarkerSync::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(DecalInteractionHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.register(CargoDockingConnectorInteractionHandler.class);
        NeoForge.EVENT_BUS.register(CargoRailPlacementInteractionHandler.class);
        NeoForge.EVENT_BUS.register(CargoProtectionHandler.class);
        NeoForge.EVENT_BUS.register(
            PlayerTradePointConnectorInteractionHandler.class);
        NeoForge.EVENT_BUS.addListener(
            PlayerTradePointConnectorSessionService::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(
            PlayerTradePointConnectorSessionService::onPlayerChangedDimension);
        if (FtbQuestCompat.initialize()) {
            LOGGER.info("[CargoVerse] FTB Quests integration enabled");
        }
        LOGGER.info("[CargoVerse] Cargo trading module bootstrap");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            WorldUiBootstrap.bootstrap();
            BlockStressValues.IMPACTS.register(
                ModBlocks.HEAVY_DOCKING_INTERFACE.get(), () -> 6.0D);
        });
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        TradeMapStructureDiscovery.tick(event.getServer());
        CargoInstanceRepository.tickSpatialIndexes(event.getServer());
        CargoPhysicalRefreshService.tick(event.getServer());
        CargoAffixScheduler.tick(event.getServer());
        CargoVisualEffects.tick(event.getServer());
        SavedDataCleanupManager.tick(event.getServer());
        WorldUiSliderSessionService.tick(event.getServer());
        PlayerTradePointConnectorSessionService.tick(event.getServer());
    }
}


