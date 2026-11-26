package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.menu.NaturalTradePointBindingMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("cargoverse_station")
@PrefixGameTestTemplate(false)
public class NaturalTradePointBindingGameTests {
    @GameTest(template = "rail_empty", batch = "natural_station_binding")
    public static void discoverByDistanceAndRevalidateMenuActions(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos relative = new BlockPos(8, 1, 8);
        helper.setBlock(relative, ModBlocks.CONTAINER_LOADING_POINT.get());
        var terminal = (CargoLocatorBlockEntity) helper.getBlockEntity(relative);
        BlockPos pos = terminal.getBlockPos();
        var near = cabinet(level, pos.above(6));
        var edge = cabinet(level, pos.above(128));
        var far = cabinet(level, pos.above(131));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "StationEditor"));
        player.setPos(pos.getCenter());
        var admin = CargoVerseAdminModeSavedData.get(level);
        var data = TradePointEconomySavedData.get(level);
        var stations = TradePointTerminalBindingService.nearby(level, terminal);

        helper.assertTrue(stations.stream().filter(s -> List.of(near.tradePointId(), edge.tradePointId(), far.tradePointId())
                .contains(s.id())).map(TradePointTerminalBindingService.Station::id).toList()
            .equals(List.of(near.tradePointId(), edge.tradePointId())), "128-block boundary or distance ordering is incorrect");

        var menu = new NaturalTradePointBindingMenu(95, player.getInventory(), terminal, List.of(
            new TradePointTerminalBindingService.Station(near.tradePointId(), "Near", 36),
            new TradePointTerminalBindingService.Station(edge.tradePointId(), "Edge", 128 * 128),
            new TradePointTerminalBindingService.Station(far.tradePointId(), "Far", 131 * 131)));
        helper.assertTrue(!menu.clickMenuButton(player, 1), "Non-admin changed a binding");
        admin.setEnabled(player.getUUID(), true);
        player.setShiftKeyDown(true);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var interaction = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        NeoForge.EVENT_BUS.post(interaction);
        helper.assertTrue(interaction.isCanceled(), "Admin's empty-hand binding gesture was not handled");
        player.setShiftKeyDown(false);
        helper.assertTrue(menu.clickMenuButton(player, 1) && menu.selectedButton() == 1
            && data.boundTerminals(near.tradePointId()).contains(pos), "First binding did not update the cabinet and menu");
        helper.assertTrue(!menu.clickMenuButton(player, 3)
            && terminal.boundTradePointInstanceId().equals(near.tradePointId()), "Out-of-range action replaced the binding");
        helper.assertTrue(menu.clickMenuButton(player, 2) && data.boundTerminals(edge.tradePointId()).contains(pos)
            && !data.boundTerminals(near.tradePointId()).contains(pos), "Rebinding left stale cabinet membership");
        helper.assertTrue(menu.clickMenuButton(player, 0) && menu.selectedButton() == 0
            && terminal.boundTradePointInstanceId().isEmpty() && !data.boundTerminals(edge.tradePointId()).contains(pos),
            "Unbinding left stale cabinet membership");
        var saved = terminal.saveWithFullMetadata(level.registryAccess());
        var reloaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
            terminal.getBlockPos(), terminal.getBlockState(), saved, level.registryAccess());
        helper.assertTrue(reloaded instanceof CargoLocatorBlockEntity restored
            && restored.boundTradePointInstanceId().isBlank()
            && !TradePointTerminalBindingService.initializeGenerated(restored, near.tradePointId())
            && !TradePointTerminalBindingService.initializeGenerated(terminal, near.tradePointId()),
            "Repeated structure initialization ignored persisted explicit unbinding");
        admin.setEnabled(player.getUUID(), false);
        level.removeBlock(near.getBlockPos(), false);
        level.removeBlock(edge.getBlockPos(), false);
        level.removeBlock(far.getBlockPos(), false);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", batch = "natural_station_binding")
    public static void generatedStationCanApplyDefinitionsWithoutChangingIdentity(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        var core = cabinet(level, pos);
        String id = core.tradePointId();
        String previous = core.tradePointDefinitionId();
        var instances = TradePointStructureInstanceSavedData.get(level);
        String dimension = level.dimension().location().toString();
        instances.register(id, previous, "test:generated_station", dimension, pos);
        instances.setMainTerminal(id, pos);

        int offset = 6;
        helper.setBlock(new BlockPos(2 + offset, 1, 2), ModBlocks.CONTAINER_LOADING_POINT.get());
        var locator = (CargoLocatorBlockEntity) helper.getBlockEntity(new BlockPos(2 + offset, 1, 2));
        helper.assertTrue(TradePointTerminalBindingService.initializeGenerated(locator, id), "Could not preset generated locator");
        var data = TradePointEconomySavedData.get(level);
        var state = TradePointDayProcessor.recoveredState(level, id);
        var oldStock = new java.util.LinkedHashMap<>(state.outputCargoUnits());
        oldStock.replaceAll((key, value) -> Math.max(1, value) + 1);
        var demand = new cn.or15.cargoverse.trade.resource.TradePointSupplyTable.Demand(
            "old_demand", net.minecraft.resources.ResourceLocation.parse("minecraft:apple"), 64, 128, 0);
        var progress = new TradePointSupplyProgress(1, List.of(demand), java.util.Map.of("old_demand", 64));
        data.put(state.withOutputInventory(oldStock).withSupply(1, progress).withCurrentDayShopSales(java.util.Map.of("old_offer", 1)));

        helper.assertTrue(!core.setTradePointDefinitionId("test:missing") && data.currentState(id).supply().equals(progress),
            "Invalid definition destroyed existing progress");
        String next = "cargoverse:resource/ground_station/woodland_logging_station";
        helper.assertTrue(core.setTradePointDefinitionId(next), "Generated anchor refused a valid definition");
        var nextDefinition = TradePointDefinitionResolver.resolve(level, id);
        var fresh = TradePointState.initial(id, level.getGameTime(), nextDefinition);
        helper.assertTrue(core.tradePointId().equals(id) && next.equals(nextDefinition.id().toString())
            && locator.boundTradePointInstanceId().equals(id) && data.boundTerminals(id).contains(locator.getBlockPos()),
            "Applying the new definition retargeted the station or a locator");
        helper.assertTrue(data.currentState(id).equals(fresh) && fresh.supply().equals(TradePointSupplyProgress.EMPTY),
            "Applying the new definition retained old stock, quota, or supply");
        data.put(fresh.withSupply(1, progress));
        helper.assertTrue(core.setTradePointDefinitionId(next) && data.currentState(id).equals(fresh),
            "Explicitly applying the same ID did not refresh the station");
        core.bindTradePointRegistration(UUID.randomUUID().toString(), previous);
        instances.register(id, previous, "test:generated_station", dimension, pos);
        helper.assertTrue(core.tradePointId().equals(id) && core.tradePointDefinitionId().equals(next)
            && instances.get(id).definitionId().equals(next), "Later structure initialization replaced an edited definition");
        var restored = TradePointEconomySavedData.load(data.save(new net.minecraft.nbt.CompoundTag(),
            level.registryAccess()), level.registryAccess());
        helper.assertTrue(restored.boundTerminals(id).contains(locator.getBlockPos())
            && restored.currentState(id).equals(fresh), "Membership or reset state was lost on save");
        helper.succeed();
    }

    private static TradePointInformationCabinetBlockEntity cabinet(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState());
        var cabinet = (TradePointInformationCabinetBlockEntity) level.getBlockEntity(pos);
        cabinet.bindTradePointRegistration(UUID.randomUUID().toString(), "cargoverse:factory/sky_station/precision_center");
        return cabinet;
    }
}
