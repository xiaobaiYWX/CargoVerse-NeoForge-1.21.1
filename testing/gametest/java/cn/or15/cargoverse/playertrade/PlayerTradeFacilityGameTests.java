package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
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

@GameTestHolder("cargoverse_station")
@PrefixGameTestTemplate(false)
public final class PlayerTradeFacilityGameTests {
    @GameTest(template="rail_empty", timeoutTicks=30, batch="core_insertion")
    public static void placementIsUnclaimedAndOnePlayerCanInsertWalletsIntoMultipleCores(GameTestHelper helper) {
        var level=helper.getLevel();
        var owner=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CoreOwner"));
        for(int i=0;i<4;i++) {
            var pos=helper.absolutePos(new BlockPos(2+i*4,1,5));
            place(level,pos,ModBlocks.PLAYER_TRADE_POINT.get());
            var core=(PlayerTradePointBlockEntity)level.getBlockEntity(pos);
            helper.assertTrue(!core.hasOwner() && !core.isOperational(),"Placement assigned ownership");
            owner.setPos(pos.getCenter());
            var wallet=new ItemStack(cn.or15.cargoverse.registry.ModItems.VOID_SETTLEMENT_UNIT.get());
            helper.assertTrue(core.claimWithSettlementUnit(owner,wallet) && wallet.isEmpty()
                && core.isOwner(owner) && core.isOperational(),"Wallet insertion did not claim a core");
            helper.assertTrue(core.tradePointDisplayName().equals("CoreOwner的贸易点"),"Default name lost");
        }
        helper.assertTrue(PlayerTradePointSavedData.get(level).countOwned(owner.getUUID())==4,
            "The removed per-owner quota still applies");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "player_facility_mass")
    public static void everyCompletePlayerTerminalWeighsExactlyOneThousand(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        for (Block block : List.of(ModBlocks.PLAYER_TRADE_POINT.get(),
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
    public static void assembledFacilitiesRetainStockAndIdentityButCannotOperate(GameTestHelper helper) {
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
        level.setBlock(vaultPos.north(), ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),
            Block.UPDATE_ALL);
        var receiver = (cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity)
            level.getBlockEntity(vaultPos.north());
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(receiver, core), "Static receiver did not bind");
        var id = core.tradePointId();
        place(level, warehousePos, ModBlocks.PLAYER_CONTAINER_LOADER.get());
        var warehouse = (cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity)level.getBlockEntity(warehousePos);
        helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(warehouse, core), "Static loading terminal did not bind");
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
            var movedReceiver = (cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity)
                level.getBlockEntity(movedCorePos.south(2));
            var movedWarehouse = (cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity)
                level.getBlockEntity(movedCorePos.east(4));
            helper.assertTrue(movedCore != null && movedVault != null && movedReceiver != null,
                "Assembly lost a controller");
            helper.assertTrue(!PlayerTradeFacilityAccess.isStatic(level, movedCorePos)
                && !movedCore.isAvailable() && !movedCore.isOperational()
                && !movedCore.requireAvailable(owner), "Mounted core remained usable");
            helper.assertTrue(movedWarehouse != null && movedWarehouse.core() == null
                && !movedWarehouse.isAreaUsable() && !movedWarehouse.executeTransaction(owner),
                "Loading terminal operated on a Sable structure");
            helper.assertTrue(movedCore.tradePointId().equals(id)
                && PlayerTradePointSavedData.get(level).countOwned(owner.getUUID()) == 1,
                "Assembly changed core identity or removed its registry entry");
            helper.assertTrue(movedVault.getInventoryOfBlock().getStackInSlot(0).getCount() == 24
                && !movedCore.isWarehouseInventoryUsable()
                && !PlayerTradeFacilityAccess.isStatic(level,movedReceiver.getBlockPos()),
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
        BlockPos corePos = origin.east(6);
        place(level, corePos, ModBlocks.PLAYER_TRADE_POINT.get());
        var core = (cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity) level.getBlockEntity(corePos);
        core.setOwner(java.util.UUID.randomUUID(), "BeaconOwner");
        var beacon = (cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(origin);
        helper.assertTrue(beacon.bindTo(core), "Beacon could not bind");
        var data = cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSavedData.get(level.getServer());
        helper.assertTrue(data.playerTradePoints().stream().anyMatch(marker -> marker.position().equals(origin)),
            "Static beacon did not publish its marker");
        var positions = new ArrayList<BlockPos>();
        for (var part : cn.or15.cargoverse.block.PlayerTradeBeaconBlock.Part.values()) {
            positions.add(part.position(origin, Direction.NORTH));
        }
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, positions, BoundingBox3i.from(positions));
        helper.assertTrue(body != null, "Beacon assembly failed");
        helper.runAfterDelay(4, () -> {
            var moved = (cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(body.getPlot().getCenterBlock());
            helper.assertTrue(moved != null && !moved.beaconBroadcasting()
                && moved.publishedBeaconPosition() == null,
                "Suspended beacon remained active or retained its map address");
            helper.assertTrue(data.playerTradePoints().stream().noneMatch(marker -> marker.position().equals(origin)
                || marker.position().equals(body.getPlot().getCenterBlock())),
                "Mounted beacon retained its old marker or published plot coordinates");
            helper.succeed();
        });
    }

    private PlayerTradeFacilityGameTests() {}
}
