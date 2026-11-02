package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics")
@PrefixGameTestTemplate(false)
public final class PlayerTradeStorageGameTests {
    private static PlayerTradeVaultReceiverBlockEntity receiver(ServerLevel level, BlockPos anchor) {
        var pos = anchor.north();
        level.setBlock(pos, ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        return (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(pos);
    }
    @GameTest(template="rail_empty", timeoutTicks=50)
    public static void tenVaultsAggregateAndTransferAcrossNativeInventories(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var vaults = new ArrayList<ItemVaultBlockEntity>();
        var receivers = new ArrayList<PlayerTradeVaultReceiverBlockEntity>();
        vaults.add(setup.vault()); receivers.add(setup.receiver());
        for (int x : new int[]{0, 2, 6, 8, 10, 12, 14, 16, 18, 20}) {
            var anchor = helper.absolutePos(new BlockPos(x, 1, 8));
            level.setBlock(anchor, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
            vaults.add((ItemVaultBlockEntity)level.getBlockEntity(anchor)); receivers.add(receiver(level, anchor));
        }
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < 10; i++) {
                helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receivers.get(i), setup.core()), "Could not bind vault " + i);
                vaults.get(i).getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 5));
            }
            helper.assertTrue(!cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receivers.get(10), setup.core())
                && receivers.get(10).bindingRejection(setup.core()).equals("vault_limit"), "Eleventh vault was not limited");
            var duplicatePos = setup.vault().getBlockPos().south();
            level.setBlock(duplicatePos, ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
                .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
            var duplicate = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(duplicatePos);
            helper.assertTrue(!cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(duplicate, setup.core()) && duplicate.bindingRejection(setup.core()).equals("storage_duplicate"),
                "Same native vault consumed another binding");
            setup.core().refreshVaultStock();
            helper.assertTrue(setup.core().listing("minecraft:bread").units() == 50, "Vault stock was not aggregated");
            var bread = ItemCargoIdentity.capture(new ItemStack(Items.BREAD), level.registryAccess());
            var transfer = setup.core().transferVaultItems(bread, 12, false);
            helper.assertTrue(setup.core().listing("minecraft:bread").units() == 38, "Cross-vault extraction failed");
            transfer.rollback(); setup.core().refreshVaultStock();
            helper.assertTrue(setup.core().listing("minecraft:bread").units() == 50, "Cross-vault rollback lost stock");
            var saved = setup.core().saveWithoutMetadata(level.registryAccess());
            setup.core().loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(receivers.subList(0, 10).stream().allMatch(value -> setup.core().isBoundComponent(
                PlayerTradePointComponentType.VAULT_RECEIVER, value.getBlockPos())), "Core reload lost receiver addresses");
            PlayerTradeLogisticsTestFixture.disconnect(receivers.get(1));
            setup.core().refreshVaultStock();
            helper.assertTrue(setup.core().listing("minecraft:bread").units() == 45
                && receivers.get(0).tradePointId() != null && receivers.get(2).tradePointId() != null,
                "Single unbind cleared unrelated receivers");
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receivers.get(10), setup.core()), "Unbind did not release vault quota");
            setup.core().unbindAllComponents();
            helper.assertTrue(receivers.stream().allMatch(value -> value.tradePointId() == null)
                && vaults.get(0).getInventoryOfBlock().getStackInSlot(0).getCount() == 5,
                "Unbinding all left stale connections or deleted native stock");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void tanksBeyondTheFormerQuotaRetainBindingsAndLiveFluidViews(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var core = setup.core(); var level = helper.getLevel();
        var tanks = new ArrayList<FluidTankBlockEntity>();
        var receivers = new ArrayList<PlayerTradeVaultReceiverBlockEntity>();
        for (int x : new int[]{0, 4, 8, 12, 16}) {
            var anchor = helper.absolutePos(new BlockPos(x, 1, 12));
            level.setBlock(anchor, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
            tanks.add((FluidTankBlockEntity)level.getBlockEntity(anchor)); receivers.add(receiver(level, anchor));
        }
        var sixth = helper.absolutePos(new BlockPos(16, 1, 16));
        level.setBlock(sixth, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var sixthReceiver = receiver(level, sixth);
        var extraVaultReceivers = new ArrayList<PlayerTradeVaultReceiverBlockEntity>();
        for (int x : new int[]{0, 6}) {
            var anchor = helper.absolutePos(new BlockPos(x, 1, 4));
            level.setBlock(anchor, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
            extraVaultReceivers.add(receiver(level, anchor));
        }
        var terminalPos = helper.absolutePos(new BlockPos(12, 1, 4));
        var terminalBlock = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(terminalPos, terminalBlock.defaultBlockState(), Block.UPDATE_ALL);
        terminalBlock.setPlacedBy(level, terminalPos, terminalBlock.defaultBlockState(), null, ItemStack.EMPTY);
        var terminal = (PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(terminalPos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(terminal, core), "Warehouse terminal could not bind");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), core), "Solid receiver failed");
            for (var entry : extraVaultReceivers) helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(entry, core), "Additional vault failed");
            for (var entry : receivers) helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(entry, core), "Tank failed to bind");
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(sixthReceiver, core),
                "Sixth tank was blocked by a removed tank or receiver quota");
            tanks.get(0).getTankInventory().fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
            tanks.get(1).getTankInventory().fill(new FluidStack(Fluids.WATER, 3000), FluidAction.EXECUTE);
            tanks.get(2).getTankInventory().fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE);
            var owner = FakePlayerFactory.get(level, new GameProfile(core.ownerId(), "FluidOwner"));
            owner.setPos(terminalPos.getCenter());
            var menu = new PlayerTradeInventoryMenu(33, owner.getInventory(), terminal);
            menu.selectWarehouse(owner, PlayerWarehouseType.LIQUID);
            var rows = core.fluidWarehouseRows();
            helper.assertTrue(rows.size() == 2 && rows.stream().filter(row -> row.cargoGoodId().equals("cargoverse:liquid/minecraft/water"))
                .anyMatch(row -> row.units() == 5000 && row.capacity() == 5 * tanks.get(0).getTankInventory().getCapacity()),
                "Fluid amounts or shared empty capacity were wrong: " + rows + "; tank capacity="
                    + tanks.get(0).getTankInventory().getCapacity());
            helper.assertTrue(menu.warehouseConnected(PlayerWarehouseType.LIQUID) && menu.warehouseConnected(PlayerWarehouseType.SOLID)
                && !menu.editingSolidWarehouse() && !terminal.executeWarehouseTransfer(owner, false)
                && terminal.warehouseTransfer().reason().equals("area_incomplete"), "Fluid route bypassed its own missing marker area or exposed incorrect state");
            helper.assertTrue(terminal.changeWarehouseCargo(owner, 1), "Fluid surface could not browse multiple fluids");
            var index = new CompoundTag();
            PlayerTradeStorageSavedData.get(level).save(index, level.registryAccess());
            helper.assertTrue(index.getList("Receivers", Tag.TAG_COMPOUND).stream()
                .filter(tag -> ((CompoundTag)tag).hasUUID("Core") && ((CompoundTag)tag).getUUID("Core").equals(core.tradePointId())).count() == 9,
                "Persistent storage index lost a medium or receiver");
            var restored = PlayerTradeStorageSavedData.load(index, level.registryAccess());
            helper.assertTrue(restored.bindings(core.tradePointId()).size() == 9
                && restored.bindings(core.tradePointId()).stream().filter(binding -> binding.type() == PlayerWarehouseType.LIQUID).count() == 6,
                "Reloading storage index lost independent types or receiver addresses");
            var coreState = core.saveWithoutMetadata(level.registryAccess());
            core.loadWithComponents(coreState, level.registryAccess());
            helper.assertTrue(core.isBoundComponent(PlayerTradePointComponentType.VAULT_RECEIVER, sixthReceiver.getBlockPos()),
                "Core reload truncated the ninth storage receiver");
            tanks.get(1).getTankInventory().drain(1000, FluidAction.EXECUTE);
            helper.runAfterDelay(11, () -> {
                PlayerTradeLogisticsNetwork.get(level).tick(level);
                helper.assertTrue(core.fluidWarehouseRows().stream().anyMatch(row -> row.cargoGoodId().equals("cargoverse:liquid/minecraft/water")
                    && row.units() == 4000), "External tank changes did not refresh observations");
                PlayerTradeLogisticsTestFixture.disconnect(receivers.get(0));
                helper.assertTrue(core.fluidWarehouseRows().stream().anyMatch(row -> row.cargoGoodId().equals("cargoverse:liquid/minecraft/water")
                    && row.units() == 2000) && core.vaultAvailable(), "Tank unbind changed solid bindings or retained fluid stock");
                helper.assertTrue(sixthReceiver.tradePointId().equals(core.tradePointId()), "Unbinding another tank cleared an unrelated receiver");
                core.deregister();
                helper.assertTrue(receivers.stream().allMatch(value -> value.tradePointId() == null)
                    && sixthReceiver.tradePointId() == null && tanks.get(0).getTankInventory().getFluidAmount() == 2000,
                    "Deregistration retained bindings or deleted native fluid");
                helper.succeed();
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=65)
    public static void mergedTanksAreExclusiveAndSplitsFollowTheAttachedTank(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper); var level = helper.getLevel();
        var bottom = helper.absolutePos(new BlockPos(7, 1, 6));
        var far = bottom.south(2);
        level.setBlock(bottom, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(far, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var low = receiver(level, bottom);
        level.setBlock(far.south(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var high = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(far.south());
        reserveTankFootprint(level, bottom);
        var corePos = helper.absolutePos(new BlockPos(0, 1, 6));
        var block = ModBlocks.PLAYER_TRADE_POINT.get();
        level.setBlock(corePos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, corePos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var other = (PlayerTradePointBlockEntity)level.getBlockEntity(corePos);
        other.setOwner(UUID.randomUUID(), "OtherFluidOwner");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(low, setup.core()) && cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(high, other), "Separate tanks failed to bind");
            mergeHorizontalTanks(level, bottom);
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(!setup.core().fluidWarehouseAvailable() && !other.fluidWarehouseAvailable(),
                    "Cross-point merged tank exposed shared fluid: low=" + low.tradePointId() + ", high=" + high.tradePointId()
                        + ", low bindings=" + PlayerTradeStorageSavedData.get(level).bindings(setup.core().tradePointId())
                        + ", high bindings=" + PlayerTradeStorageSavedData.get(level).bindings(other.tradePointId()));
                PlayerTradeLogisticsTestFixture.disconnect(low);
                helper.assertTrue(other.fluidWarehouseAvailable(), "Removing competitor did not restore tank");
                var tank = (FluidTankBlockEntity)level.getBlockEntity(bottom);
                tank.getControllerBE().getTankInventory().fill(new FluidStack(Fluids.WATER, 12000), FluidAction.EXECUTE);
                for (int x = -1; x <= 1; x++) level.removeBlock(bottom.offset(x, 0, 1), false);
                helper.runAfterDelay(8, () -> {
                    // Native tank regrouping and network refresh are queued independently.
                    helper.succeedWhen(() -> {
                        var roots = PlayerTradeStorageSavedData.get(level).resolve(level, other.tradePointId(), PlayerWarehouseType.LIQUID);
                        helper.assertTrue(roots.size() == 1 && roots.getFirst().getBlockPos().equals(far),
                            "Split tank followed stale controller instead of attached far part; roots=" + roots.stream().map(value -> value.getBlockPos().toShortString()).toList()
                                + ", far=" + far.toShortString() + ", bound=" + high.tradePointId()
                                + ", connected=" + PlayerTradeLogisticsNetwork.get(level).connected(level, other.tradePointId(), high.getBlockPos())
                                + ", rejection=" + high.bindingRejection(other)
                                + ", low=" + low.tradePointId());
                        level.removeBlock(far, false);
                        helper.assertTrue(level.getBlockState(high.getBlockPos()).isAir() && !other.fluidWarehouseAvailable(),
                            "Removing support left a usable receiver");
                    });
                });
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=55)
    public static void samePointTankMergeDoesNotDoubleCountNativeContents(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper); var level = helper.getLevel();
        var bottom = helper.absolutePos(new BlockPos(7, 1, 6));
        var far = bottom.south(2);
        level.setBlock(bottom, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(far, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var low = receiver(level, bottom);
        level.setBlock(far.south(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var high = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(far.south());
        reserveTankFootprint(level, bottom);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(low, setup.core()) && cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(high, setup.core()), "Separate tanks could not bind same point");
            mergeHorizontalTanks(level, bottom);
            helper.runAfterDelay(8, () -> {
                var tank = (FluidTankBlockEntity)level.getBlockEntity(bottom);
                tank.getControllerBE().getTankInventory().fill(new FluidStack(Fluids.WATER, 3000), FluidAction.EXECUTE);
                PlayerTradeLogisticsNetwork.get(level).tick(level);
                helper.assertTrue(setup.core().fluidWarehouseRows().size() == 1
                    && setup.core().fluidWarehouseRows().getFirst().units() == 3000,
                    "Merged tank contents counted once for each receiver: " + setup.core().fluidWarehouseRows()
                        + ", bindings=" + PlayerTradeStorageSavedData.get(level).bindings(setup.core().tradePointId()));
                helper.succeed();
            });
        });
    }
    private static void mergeHorizontalTanks(ServerLevel level, BlockPos near) {
        // A 3x3 footprint joins two initially separate tanks without requiring vertical tunnels.
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) {
            var pos = near.offset(x, 0, z);
            if (!level.getBlockState(pos).is(AllBlocks.FLUID_TANK.get()))
                level.setBlock(pos, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        }
    }
    private static void reserveTankFootprint(ServerLevel level, BlockPos near) {
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) {
            var pos = near.offset(x, 0, z);
            if (level.getBlockState(pos).isAir())
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
    private PlayerTradeStorageGameTests() {}
}
