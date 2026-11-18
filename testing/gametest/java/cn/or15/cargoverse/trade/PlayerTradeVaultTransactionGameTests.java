package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.PlayerTradeVaultGameTests;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Integration coverage of the commit phase after public/management preview validation. */
@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class PlayerTradeVaultTransactionGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 50, batch = "vault_trade_commit")
    public static void physicalStockAndMoneyMoveTogetherAndFailedInsertRefunds(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), setup.core()), "Storage setup failed");
            var core = setup.core();
            var player = FakePlayerFactory.get(level, new GameProfile(core.ownerId(), "VaultOwner"));
            var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(wallet, 1000);
            player.getInventory().setItem(0, wallet);
            var bank = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(bank, 1000);
            core.installSettlementUnit(bank);
            var data = CargoDataReloadListener.INSTANCE.get();
            var good = data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
            var definition = data.containers().stream().filter(value -> value.supports(good.cargoClass())).findFirst().orElseThrow();
            var container = new CargoContainerSnapshot("Vault integration", "", definition.template().toString(),
                definition.manufacturer().toString(), "S", 1, 100, 45,
                List.of(good.cargoClass().id()), List.of(), CurrencyService.DEFAULT_CURRENCY_ID, 0);
            var repository = CargoInstanceRepository.get(level);
            long id = repository.allocateId();
            var asset = new CargoContainerInstance(id, player.getUUID(), "vault-test", definition.id().toString(),
                container, CargoLoad.EMPTY, null, "active", "", 0, 0, BlockPos.ZERO);
            repository.save(asset);
            var inventory = setup.vault().getInventoryOfBlock();
            inventory.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 30));
            var preview = new PlayerTradeTransactionService.Preview(asset, good.id().toString(), 0, 100, 30, 1, 20, true, "");
            helper.assertTrue(PlayerTradeTransactionService.load(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), preview, 5).success(),
                "Public load commit failed");
            var loaded = repository.findById(id);
            helper.assertTrue(loaded.load().units() == 5 && inventory.getStackInSlot(0).getCount() == 25
                && CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID) == 980
                && core.walletBalance() == 1020, "Owner received free public cargo or physical money/stock diverged");
            var unloadPreview = new PlayerTradeTransactionService.Preview(loaded, good.id().toString(), 5, 100, 25, 1, 8, true, "");
            helper.assertTrue(PlayerTradeTransactionService.unload(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), unloadPreview, 2).success(),
                "Public unload commit failed");
            helper.assertTrue(repository.findById(id).load().units() == 3 && inventory.getStackInSlot(0).getCount() == 27
                && CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID) == 988
                && core.walletBalance() == 1012, "Unloading did not insert items and settle money");
            var current = repository.findById(id);
            for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, new ItemStack(Items.STONE, 64));
            var failed = new PlayerTradeTransactionService.Preview(current, good.id().toString(), 3, 100, 0, 1, 8, true, "");
            helper.assertTrue(!PlayerTradeTransactionService.unload(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), failed, 2).success(),
                "Full physical vault accepted cargo");
            helper.assertTrue(repository.findById(id).load().units() == 3
                && inventory.getStackInSlot(0).is(Items.STONE)
                && CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID) == 988
                && core.walletBalance() == 1012, "Failed insertion lost cargo, changed unrelated items or failed to refund");
            helper.succeed();
        });
    }
    private PlayerTradeVaultTransactionGameTests() {}
}
