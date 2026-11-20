package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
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
                        LogisticsTunnelEntranceBlockEntity receiver, ItemVaultBlockEntity vault) {}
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
    private static LogisticsTunnelEntranceBlockEntity receiver(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState()
            .setValue(LogisticsTunnelEntranceBlock.FACING, facing), Block.UPDATE_ALL);
        return (LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(pos);
    }




    @GameTest(template = "rail_empty", timeoutTicks = 25, batch = "storage_entrance_placement")
    public static void entrancePlacesWithoutStorageAndSidePlacementKeepsItsBackAnchor(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos support = helper.absolutePos(new BlockPos(4, 1, 4));
        var block = ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get();
        var item = new ItemStack(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos pos = support.relative(facing);
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            var context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(support), facing, support, false));
            helper.assertTrue(block.getStateForPlacement(context) != null, "Entrance rejected freestanding placement");
            level.setBlock(support, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
            var placed = block.getStateForPlacement(context);
            helper.assertTrue(placed != null && placed.getValue(LogisticsTunnelEntranceBlock.FACING) == facing,
                "Receiver placement ignored clicked face");
            var receiver = receiver(level, pos, facing);
            helper.assertTrue(receiver.attachedPosition().equals(support)
                && !receiver.getBlockState().getValue(LogisticsTunnelEntranceBlock.BOUND), "Receiver anchor or default texture state is wrong");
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



    private PlayerTradeVaultGameTests() {}
}
