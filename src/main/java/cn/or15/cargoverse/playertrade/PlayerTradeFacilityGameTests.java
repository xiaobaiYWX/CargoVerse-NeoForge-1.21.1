package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PlayerTradeFacilityGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "player_facility_quota")
    public static void unclaimedPlacementDoesNotConsumeQuotaButRegistrationDoes(GameTestHelper helper) {
        // Exercise a one-slot boundary independently of the server's configured/default quota.
        var quota = cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner;
        int previous = quota.get();
        quota.set(1);
        try {
            var level = helper.getLevel();
            var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "QuotaOwner"));
            BlockPos first = helper.absolutePos(new BlockPos(2, 1, 5));
            BlockPos second = helper.absolutePos(new BlockPos(6, 1, 5));
            var block = ModBlocks.PLAYER_TRADE_POINT.get();
            place(level, first, block);
            var core = (PlayerTradePointBlockEntity) level.getBlockEntity(first);
            helper.assertTrue(core.setOwner(owner.getUUID(), "QuotaOwner"), "First core was rejected");
            var stack = new ItemStack(block);
            var context = new BlockPlaceContext(level, owner, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(second), Direction.UP, second, false));
            helper.assertTrue(block.getStateForPlacement(context) != null && stack.getCount() == 1,
                "An unclaimed placement was rejected by ownership quota");
            var secondState = block.defaultBlockState();
            level.setBlock(second, secondState, Block.UPDATE_ALL);
            block.setPlacedBy(level, second, secondState, owner, stack);
            var unclaimed = (PlayerTradePointBlockEntity)level.getBlockEntity(second);
            helper.assertTrue(!unclaimed.hasOwner() && !unclaimed.isAvailable()
                && PlayerTradePointSavedData.get(level).countOwned(owner.getUUID()) == 1,
                "Placement automatically registered an owner");
            helper.assertTrue(!unclaimed.setOwner(owner.getUUID(), "QuotaOwner") && !unclaimed.hasOwner(),
                "Registration bypassed the configured ownership quota");
            level.removeBlock(first, false);
            helper.assertTrue(PlayerTradePointSavedData.get(level).countOwned(owner.getUUID()) == 0,
                "Removing the core retained its quota");
            helper.assertTrue(unclaimed.setOwner(owner.getUUID(), "QuotaOwner"),
                "Registration remained unavailable after freeing quota");
            helper.assertTrue(unclaimed.tradePointDisplayName().equals("QuotaOwner的贸易点"),
                "Registered core did not use the owner's default trade-point name");
            helper.succeed();
        } finally {
            quota.set(previous);
        }
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "player_facility_mass")
    public static void everyCompletePlayerTerminalWeighsExactlyOneThousand(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        for (Block block : List.of(ModBlocks.PLAYER_TRADE_POINT.get(),
            ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get(),
            ModBlocks.PLAYER_CONTAINER_LOADER.get(), ModBlocks.PLAYER_CARGO_UNLOADER.get(),
            ModBlocks.PLAYER_TRADE_BEACON.get(),
            ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get())) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var state = block.defaultBlockState().setValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
                double total = 0;
                for (BlockPos member : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 3, 4))) {
                    var memberState = level.getBlockState(member);
                    if (memberState.is(block)) {
                        total += PhysicsBlockPropertyHelper.getMass(level, member, memberState);
                    }
                }
                helper.assertTrue(total == 1000, block + "/" + facing + " weighs " + total + " Kpg");
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "player_facilities_sable")
    public static void assembledFacilitiesRetainStockAndQuotaButCannotOperate(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShipFacility"));
        BlockPos corePos = helper.absolutePos(new BlockPos(2, 1, 5));
        BlockPos warehousePos = corePos.east(4);
        BlockPos vaultPos = corePos.south(3);
        place(level, corePos, ModBlocks.PLAYER_TRADE_POINT.get());
        level.setBlock(vaultPos, com.simibubi.create.AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        var vault = (com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity)level.getBlockEntity(vaultPos);
        vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.WHEAT, 24));
        var core = (PlayerTradePointBlockEntity) level.getBlockEntity(corePos);
        helper.assertTrue(core.setOwner(owner.getUUID(), "ShipFacility"), "Static setup failed");
        level.setBlock(vaultPos.north(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState(),
            Block.UPDATE_ALL);
        var receiver = (cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity)
            level.getBlockEntity(vaultPos.north());
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receiver, core), "Static receiver did not bind");
        var id = core.tradePointId();
        place(level, warehousePos, ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get());
        var warehouse = (cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(warehousePos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(warehouse, core), "Static warehouse terminal did not bind");
        // Connect all terminal parts so Sable cannot split this fixture into independent bodies.
        for (BlockPos floor : BlockPos.betweenClosed(corePos.offset(-2, -1, -2), warehousePos.offset(2, -1, 4))) {
            level.setBlock(floor, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        var positions = new ArrayList<BlockPos>();
        for (BlockPos member : BlockPos.betweenClosed(corePos.offset(-2, -1, -2), warehousePos.offset(2, 3, 4))) {
            if (!level.getBlockState(member).isAir()) positions.add(member.immutable());
        }
        var body = SubLevelAssemblyHelper.assembleBlocks(level, corePos, positions, BoundingBox3i.from(positions));
        helper.assertTrue(body != null, "Native Sable assembly failed");
        BlockPos movedCorePos = body.getPlot().getCenterBlock();
        helper.runAfterDelay(5, () -> {
            var movedCore = (PlayerTradePointBlockEntity) level.getBlockEntity(movedCorePos);
            var movedVault = (com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity) level.getBlockEntity(movedCorePos.south(3));
            var movedReceiver = (cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity)
                level.getBlockEntity(movedCorePos.south(2));
            var movedWarehouse = (cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity)
                level.getBlockEntity(movedCorePos.east(4));
            helper.assertTrue(movedCore != null && movedVault != null && movedReceiver != null,
                "Assembly lost a controller");
            helper.assertTrue(!PlayerTradeFacilityAccess.isStatic(level, movedCorePos)
                && !movedCore.isAvailable() && !movedCore.isOperational()
                && !movedCore.requireAvailable(owner), "Mounted core remained usable");
            helper.assertTrue(movedWarehouse != null && movedWarehouse.core() == null
                && !movedWarehouse.openSettings(owner) && !movedWarehouse.executeWarehouseTransfer(owner, false),
                "Warehouse terminal operated on a Sable structure");
            helper.assertTrue(movedCore.tradePointId().equals(id)
                && PlayerTradePointSavedData.get(level).countOwned(owner.getUUID()) == 1,
                "Assembly changed core identity or freed its quota");
            helper.assertTrue(movedVault.getInventoryOfBlock().getStackInSlot(0).getCount() == 24
                && !movedCore.isWarehouseInventoryUsable() && movedReceiver.tradePointId() == null
                && !movedReceiver.bindTo(movedCore)
                && PlayerTradeStorageSavedData.get(level).resolve(level, id, PlayerWarehouseType.SOLID).isEmpty(),
                "Suspension lost Create items/receiver bindings or allowed warehouse use");
            helper.succeed();
        });
    }

    private static void place(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "player_beacon_sable")
    public static void assemblingBeaconWithdrawsItsOldStaticMapMarker(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(4, 1, 4));
        place(level, origin, ModBlocks.PLAYER_TRADE_BEACON.get());
        var data = cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSavedData.get(level.getServer());
        helper.assertTrue(data.navigationMarkers().stream().anyMatch(marker -> marker.position().equals(origin)),
            "Static beacon did not publish its marker");
        var positions = new ArrayList<BlockPos>();
        for (var part : cn.or15.cargoverse.block.PlayerTradeBeaconBlock.Part.values()) {
            positions.add(part.position(origin, Direction.NORTH));
        }
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, positions, BoundingBox3i.from(positions));
        helper.assertTrue(body != null, "Beacon assembly failed");
        helper.runAfterDelay(4, () -> {
            var moved = (PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(body.getPlot().getCenterBlock());
            helper.assertTrue(moved != null && moved.beaconBroadcasting()
                && moved.publishedBeaconPosition() == null,
                "Suspending a beacon changed its configured broadcast state or retained its map address");
            helper.assertTrue(data.navigationMarkers().stream().noneMatch(marker -> marker.position().equals(origin)
                || marker.position().equals(body.getPlot().getCenterBlock())),
                "Mounted beacon retained its old marker or published plot coordinates");
            helper.succeed();
        });
    }

    private PlayerTradeFacilityGameTests() {}
}
