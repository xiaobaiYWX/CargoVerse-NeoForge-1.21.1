package cn.or15.cargoverse;

import cn.or15.cargoverse.command.CargoVerseCommands;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.maintenance.SavedDataCleanupManager;
import cn.or15.cargoverse.network.CargoVerseNetwork;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModCreativeTabs;
import cn.or15.cargoverse.registry.ModDataComponents;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.registry.ModParticles;
import cn.or15.cargoverse.system.CargoVerseSystems;
import cn.or15.cargoverse.worldui.WorldUiBootstrap;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSessionService;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(CargoVerseMod.MOD_ID)
public class CargoVerseMod {
    public static final String MOD_ID = "cargoverse";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public CargoVerseMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, CargoVerseConfig.SPEC);
        var legacyChartTable = ResourceLocation.fromNamespaceAndPath(MOD_ID, "trade_map_table");
        ModBlocks.BLOCKS.addAlias(legacyChartTable, ModBlocks.TRADE_POINT_PROSPERITY_PANEL.getId());
        ModItems.ITEMS.addAlias(legacyChartTable, ModItems.TRADE_POINT_PROSPERITY_PANEL.getId());
        ModBlockEntities.BLOCK_ENTITY_TYPES.addAlias(
            legacyChartTable, ModBlockEntities.TRADE_POINT_PROSPERITY_PANEL.getId());
        ModDataComponents.DATA_COMPONENT_TYPES.register(modBus);
        ModFluids.FLUID_TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModParticles.PARTICLE_TYPES.register(modBus);
        modBus.addListener(CargoVerseNetwork::register);
        modBus.addListener(this::commonSetup);
        CargoVerseSystems.registerGameEvents(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(CargoVerseCommands::register);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
        LOGGER.info("[CargoVerse] Cargo trading module bootstrap");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(WorldUiBootstrap::bootstrap);
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        CargoVerseSystems.tick(event.getServer());
        SavedDataCleanupManager.tick(event.getServer());
        WorldUiSliderSessionService.tick(event.getServer());
        cn.or15.cargoverse.worldui.action.WorldUiInteractionService.tick(event.getServer());
    }
}


