package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PlayerTradeVaultGameTests {
    public record Setup(PlayerTradePointBlockEntity core,
                        PlayerTradeVaultReceiverBlockEntity receiver, ItemVaultBlockEntity vault) {}
    public static Setup setup(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos corePos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos vaultPos = helper.absolutePos(new BlockPos(4, 1, 6));
        place(level, corePos, ModBlocks.PLAYER_TRADE_POINT.get());
        level.setBlock(vaultPos, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        var core = (PlayerTradePointBlockEntity)level.getBlockEntity(corePos);
        core.setOwner(UUID.randomUUID(), "VaultOwner");
        var receiver = receiver(level, vaultPos.north(), Direction.NORTH);
        return new Setup(core, receiver, (ItemVaultBlockEntity)level.getBlockEntity(vaultPos));
    }
    private static void place(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }
    private static PlayerTradeVaultReceiverBlockEntity receiver(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, facing), Block.UPDATE_ALL);
        return (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(pos);
    }
    @GameTest(template = "rail_empty", timeoutTicks = 50, batch = "vault_exact_native")
    public static void nativeVaultOwnsExactItemsAndTerminalsOnlySaveOffers(GameTestHelper helper) {
        var setup = setup(helper);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver, setup.core), "Receiver failed to bind its native vault");
            var registries = helper.getLevel().registryAccess();
            ItemStack named = new ItemStack(Items.DIAMOND_SWORD);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Trade blade"));
            named.set(DataComponents.DAMAGE, 7);
            var identity = ItemCargoIdentity.capture(named, registries);
            setup.vault.getInventoryOfBlock().setStackInSlot(0, named.copy());
            setup.vault.getInventoryOfBlock().setStackInSlot(1, new ItemStack(Items.DIAMOND_SWORD));
            setup.core.configureWarehouseItemOffer(identity, new ItemTradeOffer(3, 7, true, true));
            setup.core.refreshVaultStock();
            var listing = setup.core.listing(identity.key().toString());
            helper.assertTrue(listing.units() == 1 && listing.salePrice() == 7, "Exact components were merged or offer was missing");
            var transfer = setup.core.transferVaultItems(identity, 1, false);
            helper.assertTrue(setup.vault.getInventoryOfBlock().getStackInSlot(0).isEmpty()
                && !setup.vault.getInventoryOfBlock().getStackInSlot(1).isEmpty(), "Extraction removed the wrong variant");
            transfer.rollback();
            helper.assertTrue(ItemStack.isSameItemSameComponents(setup.vault.getInventoryOfBlock().getStackInSlot(0), named),
                "Rollback lost native item components");
            var saved = setup.core.saveWithoutMetadata(registries);
            helper.assertTrue(saved.contains("TradeOffers") && !saved.contains("ItemWarehouse")
                && !setup.core.saveWithoutMetadata(registries).contains("ItemWarehouse")
                && !setup.core.getUpdateTag(registries).contains("TradeOffers"), "Owned items or full component offers leaked into terminal storage/network");
            setup.core.loadWithComponents(saved, registries);
            helper.assertTrue(setup.core.listing(identity.key().toString()).salePrice() == 7,
                "Core reload lost exact item offer configuration");
            helper.getLevel().removeBlock(setup.core.getBlockPos(), false);
            helper.assertTrue(!setup.receiver.getBlockState().getValue(PlayerTradeVaultReceiverBlock.BOUND)
                && !setup.vault.getInventoryOfBlock().getStackInSlot(0).isEmpty(), "Core removal deleted vault items or kept receiver lit");
            helper.succeed();
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 70, batch = "vault_capacity_native")
    public static void vaultCapacityIsPhysicalAndSimulatedAdmissionDoesNotMutate(GameTestHelper helper) {
        var setup = setup(helper);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver, setup.core), "Receiver did not bind");
            var iron = ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT), helper.getLevel().registryAccess());
            var sword = ItemCargoIdentity.capture(new ItemStack(Items.IRON_SWORD), helper.getLevel().registryAccess());
            var handler = setup.vault.getInventoryOfBlock();
            for (int slot = 0; slot < handler.getSlots(); slot++) handler.setStackInSlot(slot, new ItemStack(Items.STONE, 64));
            handler.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 60));
            handler.setStackInSlot(1, ItemStack.EMPTY);
            helper.assertTrue(setup.core.insertableWarehouseItems(iron, 1000) == 68
                && setup.core.insertableWarehouseItems(sword, 1000) == 1
                && handler.getStackInSlot(0).getCount() == 60 && handler.getStackInSlot(1).isEmpty(),
                "Admission ignored stack limits/components or mutated stock");
            var transfer = setup.core.transferVaultItems(iron, 68, true);
            transfer.complete();
            helper.assertTrue(handler.getStackInSlot(0).getCount() == 64 && handler.getStackInSlot(1).getCount() == 64
                && setup.core.insertableWarehouseItems(iron, 1) == 0, "Real insertion did not match simulation");
            setup.core.configureWarehouseItemOffer(iron, new ItemTradeOffer(3, 5, true, true));
            helper.assertTrue(setup.core.listing("minecraft:iron_ingot").purchasableUnits() == 0
                && setup.core.listing("minecraft:iron_ingot").sellableUnits() == 128,
                "Trading amounts ignored physical stock/capacity");
            handler.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 4));
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(setup.core.listing("minecraft:iron_ingot").units() == 68,
                    "External automation changes never reached stock observations");
                helper.succeed();
            });
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 65, batch = "vault_split_anchor")
    public static void splitVaultFollowsAttachedPartNotOldController(GameTestHelper helper) {
        var setup = setup(helper);
        var level = helper.getLevel();
        BlockPos left = setup.vault.getBlockPos();
        var axis = com.simibubi.create.content.logistics.vault.ItemVaultBlock.HORIZONTAL_AXIS;
        level.setBlock(left, AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
        level.setBlock(left.east(), AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
        level.setBlock(left.east(2), AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
        level.removeBlock(setup.receiver.getBlockPos(), false);
        var receiver = receiver(level, left.east(2).north(), Direction.NORTH);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receiver, setup.core), "Multi-vault receiver could not bind");
            var right = (ItemVaultBlockEntity)level.getBlockEntity(left.east(2));
            setup.vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 10));
            right.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 30));
            setup.core.refreshVaultStock();
            helper.assertTrue(setup.core.listing("minecraft:iron_ingot").units() == 40, "Vault did not combine before split");
            level.removeBlock(left.east(), false);
            helper.runAfterDelay(8, () -> {
                setup.core.refreshVaultStock();
                helper.assertTrue(setup.core.listing("minecraft:iron_ingot").units() == 30
                    && receiver.getBlockState().getValue(PlayerTradeVaultReceiverBlock.BOUND),
                    "Split followed old controller or lost the receiver binding");
                level.removeBlock(right.getBlockPos(), false);
                helper.assertTrue(level.getBlockState(receiver.getBlockPos()).isAir(),
                    "Removing attached vault left receiver: " + level.getBlockState(receiver.getBlockPos()));
                helper.assertTrue(setup.core.componentPosition(PlayerTradePointComponentType.VAULT_RECEIVER) == null,
                    "Removing receiver retained core binding");
                helper.succeed();
            });
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 70, batch = "vault_merge_exclusive")
    public static void mergingBoundVaultsSuspendsBothUntilConflictIsRemoved(GameTestHelper helper) {
        var setup = setup(helper);
        var level = helper.getLevel();
        var left = setup.vault.getBlockPos();
        var axis = com.simibubi.create.content.logistics.vault.ItemVaultBlock.HORIZONTAL_AXIS;
        level.setBlock(left, AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
        level.setBlock(left.east(2), AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
        BlockPos secondCorePos = helper.absolutePos(new BlockPos(1, 1, 7));
        place(level, secondCorePos, ModBlocks.PLAYER_TRADE_POINT.get());
        var secondCore = (PlayerTradePointBlockEntity)level.getBlockEntity(secondCorePos);
        secondCore.setOwner(UUID.randomUUID(), "OtherVault");
        var otherReceiver = receiver(level, left.east(2).north(), Direction.NORTH);
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver, setup.core), "First vault could not bind");
            var extra = receiver(level, left.south(), Direction.SOUTH);
            helper.assertTrue(!cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(extra, secondCore), "One vault was claimed by two cores");
            level.removeBlock(extra.getBlockPos(), false);
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(otherReceiver, secondCore), "Rejected duplicate claim leaked the second core's binding");
            level.setBlock(left.east(), AllBlocks.ITEM_VAULT.getDefaultState().setValue(axis, Direction.Axis.X), Block.UPDATE_ALL);
            helper.runAfterDelay(8, () -> {
                var bindings = PlayerTradeStorageSavedData.get(level);
                helper.assertTrue(bindings.resolve(level, setup.core.tradePointId(), PlayerWarehouseType.SOLID).isEmpty()
                    && bindings.resolve(level, secondCore.tradePointId(), PlayerWarehouseType.SOLID).isEmpty(), "Merged shared vault remained tradable");
                PlayerTradeLogisticsTestFixture.disconnect(otherReceiver);
                helper.assertTrue(!bindings.resolve(level, setup.core.tradePointId(), PlayerWarehouseType.SOLID).isEmpty(),
                    "Removing competing receiver did not restore original receiver's access");
                helper.succeed();
            });
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 25, batch = "vault_receiver_placement")
    public static void receiverAttachesOnlyToVaultAndEveryFacingKeepsItsBackAnchor(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos support = helper.absolutePos(new BlockPos(4, 1, 4));
        var block = ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get();
        var item = new ItemStack(block);
        for (Direction facing : Direction.values()) {
            BlockPos pos = support.relative(facing);
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            var context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(support), facing, support, false));
            helper.assertTrue(block.getStateForPlacement(context) == null, "Receiver accepted non-vault support");
            level.setBlock(support, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
            var placed = block.getStateForPlacement(context);
            helper.assertTrue(placed != null && placed.getValue(PlayerTradeVaultReceiverBlock.FACING) == facing,
                "Receiver placement ignored clicked face");
            var receiver = receiver(level, pos, facing);
            helper.assertTrue(receiver.storagePosition().equals(support)
                && !receiver.getBlockState().getValue(PlayerTradeVaultReceiverBlock.BOUND), "Receiver anchor or default texture state is wrong");
            level.removeBlock(pos, false);
            level.removeBlock(support, false);
        }
        helper.succeed();
    }
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "vault_slot_journal")
    public static void slotJournalRefusesShortagesAndNeverOverwritesUnrelatedSlots(GameTestHelper helper) {
        var inventory = new net.neoforged.neoforge.items.ItemStackHandler(3);
        inventory.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 3));
        inventory.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 4));
        boolean rejected = false;
        try { VaultItemTransfer.execute(inventory, new ItemStack(Items.IRON_INGOT), 8, false); }
        catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected && inventory.getStackInSlot(0).getCount() == 3
            && inventory.getStackInSlot(1).getCount() == 4, "Shortage partially mutated inventory");
        var receipt = VaultItemTransfer.execute(inventory, new ItemStack(Items.IRON_INGOT), 5, false);
        inventory.setStackInSlot(2, new ItemStack(Items.DIAMOND));
        receipt.rollback();
        helper.assertTrue(inventory.getStackInSlot(0).getCount() == 3
            && inventory.getStackInSlot(1).getCount() == 4 && inventory.getStackInSlot(2).is(Items.DIAMOND),
            "Rollback replaced unrelated automation changes");
        helper.succeed();
    }
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "vault_invalid_offers")
    public static void invalidOffersStayRecoverableWithoutOwningOrDeletingItems(GameTestHelper helper) {
        var inventory = new PlayerTradeVaultInventory();
        var envelope = new net.minecraft.nbt.CompoundTag();
        var rows = new net.minecraft.nbt.ListTag();
        var invalid = new net.minecraft.nbt.CompoundTag();
        invalid.putString("Item", "invalid item identifier");
        rows.add(invalid);
        envelope.put("Offers", rows);
        inventory.readOffers(envelope, helper.getLevel().registryAccess());
        helper.assertTrue(!inventory.error().isEmpty() && inventory.writeOffers().equals(envelope),
            "Malformed offer configuration was silently discarded");
        boolean rejected = false;
        try {
            inventory.configure(ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT),
                helper.getLevel().registryAccess()), new ItemTradeOffer(3, 5, true, true));
        } catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, "Configuration overwrote unrecovered malformed offers");
        inventory.readOffers(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(inventory.error().isEmpty(), "Valid reload retained a stale configuration error");
        helper.succeed();
    }
    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "warehouse_offer_editor")
    public static void editorRequiresStockedVariantAndDelistsOnlySelectedMode(GameTestHelper helper) {
        var setup = setup(helper);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver, setup.core), "Vault receiver did not bind");
            var core = setup.core;
            var inventory = setup.vault.getInventoryOfBlock();
            inventory.setStackInSlot(0, new ItemStack(Items.WHEAT, 2));
            inventory.setStackInSlot(1, new ItemStack(Items.BREAD, 3));
            core.configureListingOffer("minecraft:wheat", true, 9, true);
            core.configureListingOffer("minecraft:wheat", false, 5, true);
            core.configureListingOffer("minecraft:bread", true, 11, true);
            boolean rejected = false;
            try { core.configureListingOffer("minecraft:carrot", false, 3, true); }
            catch (IllegalArgumentException expected) { rejected = true; }
            helper.assertTrue(rejected, "An item with no warehouse sample was listed");
            var named = new ItemStack(Items.WHEAT);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Different wheat"));
            var identity = ItemCargoIdentity.capture(named, helper.getLevel().registryAccess());
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().option(identity,
                cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().rules().resolve(identity.itemId()));
            rejected = false;
            try { core.configureListingOffer(identity.key().toString(), false, 3, true); }
            catch (IllegalArgumentException expected) { rejected = true; }
            helper.assertTrue(rejected, "A different component variant bypassed the sample requirement");
            core.configureListingOffer("minecraft:wheat", true, 0, false);
            var wheat = core.listing("minecraft:wheat");
            helper.assertTrue(!wheat.salesEnabled() && wheat.salePrice() == 0
                && wheat.purchasesEnabled() && wheat.purchasePrice() == 5 && wheat.units() == 2
                && core.listing("minecraft:bread").salePrice() == 11,
                "Delisting modified another mode, item or native stock");
            inventory.setStackInSlot(0, ItemStack.EMPTY);
            core.refreshVaultStock();
            helper.assertTrue(core.listing("minecraft:wheat").purchasesEnabled()
                && core.listing("minecraft:wheat").purchasableUnits() > 0,
                "Zero-stock replenishment lost its already configured purchase offer");
            core.configureListingOffer("minecraft:wheat", false, 0, false);
            var offers = core.saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("TradeOffers")
                .getList("Offers", net.minecraft.nbt.Tag.TAG_COMPOUND);
            helper.assertTrue(offers.size() == 1 && offers.getCompound(0).getString("Item").equals("minecraft:bread")
                && !offers.getCompound(0).contains("SaleReserve") && !offers.getCompound(0).contains("PurchaseTarget")
                && inventory.getStackInSlot(1).getCount() == 3,
                "Clearing selected offer deleted other prices, items, or retained threshold fields");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 35, batch = "core_goods_permissions")
    public static void warehouseGoodsEditorIsOwnerOnlyAndWorksBeforeVaultBinding(GameTestHelper helper) {
        var setup = setup(helper);
        var core = setup.core;
        var level = helper.getLevel();
        var owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(core.ownerId(), "GoodsOwner"));
        var manager = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(UUID.randomUUID(), "GoodsManager"));
        var stranger = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(UUID.randomUUID(), "GoodsVisitor"));
        core.addManager(manager.getUUID(), "GoodsManager");
        for (var player : java.util.List.of(owner, manager, stranger))
            player.setPos(Vec3.atCenterOf(core.getBlockPos()));
        BlockPos warehousePos = helper.absolutePos(new BlockPos(2, 1, 6));
        place(level, warehousePos, ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get());
        var warehouse = (cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(warehousePos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(warehouse, core), "Warehouse terminal did not bind");
        for (var player : java.util.List.of(owner, manager, stranger)) player.setPos(Vec3.atCenterOf(warehousePos));
        helper.assertTrue(!core.vaultAvailable() && warehouse.openSettings(owner),
            "Owner could not configure goods before binding a vault");
        var opened = warehouse.createMenu(19, owner.getInventory(), owner);
        helper.assertTrue(opened instanceof cn.or15.cargoverse.menu.PlayerTradeInventoryMenu
            && opened.stillValid(owner), "Warehouse did not create a valid goods editor");
        helper.assertTrue(!warehouse.openSettings(manager) && !warehouse.openSettings(stranger)
            && warehouse.createMenu(20, manager.getInventory(), manager) == null,
            "Delegation or direct menu creation bypassed goods editor owner permissions");
        var menu = new cn.or15.cargoverse.menu.PlayerTradeInventoryMenu(21, owner.getInventory(), warehouse);
        owner.setPos(Vec3.atCenterOf(core.getBlockPos().east(10)));
        helper.assertTrue(!menu.stillValid(owner), "Distant editor remained valid");
        owner.setPos(Vec3.atCenterOf(core.getBlockPos()));
        core.setRemoved();
        helper.assertTrue(!menu.stillValid(owner), "Removed core remained an editable menu target");
        core.clearRemoved();
        helper.succeed();
    }
    private PlayerTradeVaultGameTests() {}
}
