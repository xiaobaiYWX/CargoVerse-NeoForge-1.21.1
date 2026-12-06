package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket.ManufacturerExperience;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_station")
@PrefixGameTestTemplate(false)
public class TradePointSupplyGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "trade_point_supply")
    public static void sharedSupplyCapsDeliveryUnlocksQuotesAndRepeats(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = CargoDataReloadListener.INSTANCE.get();
        var defId = ResourceLocation.parse("cargoverse:factory/sky_station/precision_center");
        var definition = CargoDataReloadListener.INSTANCE.snapshot().tradePoints().get(defId);
        helper.assertTrue(definition != null, "Missing precision center trade point definition");
        String point = "supply-" + UUID.randomUUID();
        var cabinetPos = new BlockPos(1, 1, 1);
        helper.setBlock(cabinetPos, ModBlocks.TRADE_POINT_INFORMATION_CABINET.get());
        var cabinet = (TradePointInformationCabinetBlockEntity) helper.getBlockEntity(cabinetPos);
        TradePointStructureInstanceSavedData.get(level).register(point, defId.toString(), "test:precision_center",
            level.dimension().location().toString(), cabinet.getBlockPos());
        cabinet.bindTradePointRegistration(point, defId.toString());

        var terminalPos = new BlockPos(10, 1, 10);
        helper.setBlock(terminalPos, ModBlocks.MATERIAL_SUPPLY_TERMINAL.get());
        var controller = helper.absolutePos(terminalPos);
        helper.assertTrue(CargoUnloaderBlock.placeMissingParts(level, controller, Direction.NORTH), "Supply footprint blocked");
        var terminal = (CargoUnloaderBlockEntity) helper.getBlockEntity(terminalPos);
        var locatorPos = new BlockPos(14, 1, 14);
        helper.setBlock(locatorPos, ModBlocks.CONTAINER_UNLOADING_POINT.get());
        ((CargoLocatorBlockEntity) helper.getBlockEntity(locatorPos)).bindTradePointInstance(point);

        var first = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "SupplierOne"));
        var second = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "SupplierTwo"));
        first.setPos(controller.getCenter());
        second.setPos(controller.getCenter());
        var admin = cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData.get(level);
        admin.setEnabled(first.getUUID(), true);
        var stations = TradePointTerminalBindingService.nearby(level, terminal);
        int button = java.util.stream.IntStream.range(0, stations.size())
            .filter(i -> point.equals(stations.get(i).id())).findFirst().orElseThrow() + 1;
        var menu = new cn.or15.cargoverse.menu.NaturalTradePointBindingMenu(96, first.getInventory(), terminal, stations);
        helper.assertTrue(menu.clickMenuButton(first, button), "Generated station did not accept an added supply terminal");
        helper.assertTrue(menu.clickMenuButton(first, 0) && !TradePointEconomySavedData.get(level).boundTerminals(point).contains(controller),
            "Retrofitted supply terminal could not be unbound");
        helper.assertTrue(menu.clickMenuButton(first, button), "Supply terminal could not be rebound");
        helper.assertTrue(TradePointTerminalBindingService.canEdit(first, helper.getBlockEntity(locatorPos)),
            "Generated locator binding could not be edited");
        admin.setEnabled(first.getUUID(), false);
        helper.assertTrue(point.equals(terminal.boundTradePointInstanceId())
            && TradePointEconomySavedData.get(level).boundTerminals(point).contains(controller), "Could not retrofit a generated station");
        var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(wallet, 100);
        second.getInventory().setItem(0, wallet);

        helper.assertTrue(terminal.setRequestedUnits(1024), "Could not set the supply quantity");
        var economy = TradePointEconomySavedData.get(level);
        var state = economy.getOrCreate(point, level.getGameTime(), definition);
        String unlock = "create:redstone_link";
        helper.assertTrue(state.prosperityLevel() == 0 && state.sale(unlock).isEmpty(), "Level-one quote started unlocked");
        var box = data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
        var equipment = new CargoContainerSnapshot(box.displayName(), "", box.template().toString(), box.manufacturer().toString(),
            "S", 1, box.capacity(), box.emptyMass(), box.allowedCargoClasses().stream().map(CargoClass::id).toList(), List.of(), "", 0);
        var repository = CargoInstanceRepository.get(level);
        var physical = new CargoPhysicalState(level.dimension().location().toString(), "", "", -1, "",
            helper.absolutePos(locatorPos.above()), 1, 1, 1, 1);
        long id = repository.allocateId();

        var openingExperience = deliver(helper, terminal, first, id, equipment, box.id(), physical, "cargoverse:industrial_components", 256, 0);
        helper.assertTrue(openingExperience.equals(new ManufacturerExperience("HRI", 0, 2, 100)),
            "Supply confirmation did not show the manufacturer's starting balance and gain");
        state = economy.currentState(point);
        helper.assertTrue(state.prosperityLevel() == 0 && state.sale(unlock).isEmpty(), "A partial demand unlocked the next stage");
        var resumed = TradePointEconomySavedData.load(economy.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(resumed.currentState(point).supply().equals(state.supply()), "Partial demand did not survive save and load");

        id = repository.allocateId();
        deliver(helper, terminal, second, id, equipment, box.id(), physical, "cargoverse:industrial_components", 257, 1);
        deliver(helper, terminal, second, id, equipment, box.id(), physical, "cargoverse:standard_fasteners", 512, 0);
        deliver(helper, terminal, second, id, equipment, box.id(), physical, "cargoverse:cushioning_module", 512, 0);
        helper.assertTrue(economy.currentState(point).prosperityLevel() == 0,
            "Three completed demands unlocked a four-demand stage");
        var remainingExperience = deliver(helper, terminal, second, id, equipment, box.id(), physical, "cargoverse:textile_bundle", 512, 0);
        helper.assertTrue(remainingExperience.equals(new ManufacturerExperience("HRI", 9, 3, 100)),
            "Supply confirmation did not use the submitting player's experience");
        state = economy.currentState(point);
        helper.assertTrue(state.prosperityLevel() == 1 && state.supply().generation() == 1
            && state.sale(unlock).isPresent(), "Completed supply stage did not unlock level one");
        var profiles = PlayerShippingProfileSavedData.get(level);
        helper.assertTrue(profiles.manufacturerReputation(first.getUUID(), definition.manufacturer()) == 2
            && profiles.manufacturerReputation(second.getUUID(), definition.manufacturer()) == 12,
            "Reputation did not follow each player's contribution");
        helper.assertTrue(CurrencyService.availableValue(second, CurrencyService.DEFAULT_CURRENCY_ID) == 100,
            "Supplying cargo changed the wallet");

        economy.put(state.withSupply(definition.maxProsperityLevel(), state.supply().advance()));
        deliver(helper, terminal, second, id, equipment, box.id(), physical, "minecraft:copper_ingot", 128, 0);
        deliver(helper, terminal, second, id, equipment, box.id(), physical, "minecraft:redstone", 128, 0);
        state = economy.currentState(point);
        helper.assertTrue(state.prosperityLevel() == definition.maxProsperityLevel() && state.supply().generation() == 3
            && state.supply().demands().isEmpty() && TradePointSupplyService.requirements(level, point).size() == 2,
            "Max-level supply did not open a fresh round");
        helper.succeed();
    }

    private static ManufacturerExperience deliver(GameTestHelper helper, CargoUnloaderBlockEntity terminal, ServerPlayer player, long id,
        CargoContainerSnapshot equipment, ResourceLocation definitionId, CargoPhysicalState physical,
        String cargo, int count, int expectedRemaining) {
        var level = helper.getLevel();
        var data = CargoDataReloadListener.INSTANCE.get();
        var repository = CargoInstanceRepository.get(level);
        var asset = new CargoContainerInstance(id, player.getUUID(), "supply", definitionId.toString(), equipment,
            CargoLoad.EMPTY, physical, "active", "", 0, 0, terminal.getBlockPos());
        var definition = data.container(definitionId).orElseThrow();
        var good = data.good(ResourceLocation.parse(cargo)).orElseThrow();
        repository.save(CargoLoadAssembler.append(level, asset, definition, good, count, CurrencyService.DEFAULT_CURRENCY_ID, 0, 0));
        helper.assertTrue(terminal.scanContainer() && terminal.unloadSelectedCargo(player),
            "Supply terminal did not open confirmation for " + cargo);
        var token = CargoTransferTestAccess.pendingToken(player);
        var draft = CargoTransferOrderDraft.forSelection(CargoTransferOrderPacket.Operation.SUPPLY, terminal.getBlockPos(),
            terminal.getTradePointId(), id, cargo, terminal.display().requestedUnits());
        var preview = TradePointSupplyService.preview(player, level, draft);
        var expected = preview.manufacturerExperience();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(),
            net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            CargoTransferOrderPacket.STREAM_CODEC.encode(buffer,
                preview.packet(terminal.getBlockPos(), token, CargoTransferOrderPacket.Phase.PREVIEW));
            var decoded = CargoTransferOrderPacket.STREAM_CODEC.decode(buffer);
            helper.assertTrue(expected.equals(decoded.manufacturerExperience()) && !buffer.isReadable(),
                "Supply experience did not round-trip in the confirmation packet");
        } finally {
            buffer.release();
        }
        CargoTransferOrderService.confirm(player, terminal.getBlockPos(), token);
        var result = TradePointSupplyService.result(draft, token, preview, Component.empty());
        helper.assertTrue(expected.equals(result.manufacturerExperience()),
            "Committed supply lost the experience values needed for the result animation");
        var delivered = repository.peekById(id);
        helper.assertTrue(delivered.load().units() == expectedRemaining, "Unexpected remaining cargo for " + cargo + ": expected " + expectedRemaining + ", got " + delivered.load().units());
        repository.save(delivered.withPhysical(null));
        return expected;
    }
}
