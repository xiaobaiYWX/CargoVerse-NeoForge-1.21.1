package cn.or15.cargoverse.trademap;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.TradeMapTableBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSavedData;
import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Isolated server-world coverage for the trade-map feature blocks. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class TradeMapGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos NAVIGATION_MARK = new BlockPos(2, 2, 2);
    private static final BlockPos TABLE_ORIGIN = new BlockPos(5, 2, 5);

    private TradeMapGameTests() {
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20,
              batch = "trade_map_navigation_access")
    public static void unboundBeaconCanBroadcastAndHideWithoutClaimingOwnership(GameTestHelper helper) {
        BlockState state = ModBlocks.PLAYER_TRADE_BEACON.get().defaultBlockState();
        for (var part : PlayerTradeBeaconBlock.Part.values()) {
            helper.setBlock(part.position(NAVIGATION_MARK, Direction.NORTH),
                state.setValue(PlayerTradeBeaconBlock.PART, part));
        }
        PlayerTradePointAuxiliaryBlockEntity beacon = helper.getBlockEntity(NAVIGATION_MARK);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        helper.assertTrue(beacon.updateBeaconBroadcastName(player, "North Gate"),
            "Unbound beacon rejected a name change");
        var data = TradeMapSharedMarkerSavedData.get(helper.getLevel().getServer());
        var marker = data.navigationMarkers().stream()
            .filter(value -> value.displayName().equals("North Gate")).findFirst().orElseThrow();
        helper.assertTrue(marker.visibleTo(player.getUUID()), "Unbound beacon failed to broadcast");
        helper.assertTrue(beacon.tradePointId() == null && beacon.ownerId() == null,
            "Editing an unbound beacon claimed player ownership");
        helper.assertTrue(beacon.toggleBeaconBroadcast(player), "Unbound broadcast toggle was rejected");
        helper.assertTrue(data.navigationMarkers().stream()
            .filter(value -> value.markerId().equals(marker.markerId()))
            .noneMatch(value -> value.visibleTo(player.getUUID())), "Broadcast-off remained visible to owner");
        helper.assertTrue(beacon.toggleBeaconBroadcast(player), "Broadcast could not be restarted");
        PlayerTradePointBeaconSync.remove(helper.getLevel(), beacon.getBlockPos());
        helper.assertTrue(data.navigationMarkers().stream()
            .noneMatch(value -> value.markerId().equals(marker.markerId())), "Removal left a live broadcast");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20, batch = "trade_map_beacon_binding")
    public static void beaconBindingChangesMarkerTypeAndKeepsManagementPermissions(GameTestHelper helper) {
        BlockState beaconState = ModBlocks.PLAYER_TRADE_BEACON.get().defaultBlockState();
        for (var part : PlayerTradeBeaconBlock.Part.values()) {
            helper.setBlock(part.position(NAVIGATION_MARK, Direction.NORTH),
                beaconState.setValue(PlayerTradeBeaconBlock.PART, part));
        }
        BlockPos corePos = new BlockPos(6, 2, 2);
        BlockState coreState = ModBlocks.PLAYER_TRADE_POINT.get().defaultBlockState();
        for (var part : PlayerTradePointBlock.Part.values()) {
            helper.setBlock(part.position(corePos, Direction.NORTH),
                coreState.setValue(PlayerTradePointBlock.PART, part));
        }
        PlayerTradePointBlockEntity core = helper.getBlockEntity(corePos);
        PlayerTradePointAuxiliaryBlockEntity beacon = helper.getBlockEntity(NAVIGATION_MARK);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        core.setOwner(player.getUUID(), "Owner");
        core.setTradePointDisplayName("Test Trade Point");
        PlayerTradePointBeaconSync.register(helper.getLevel(), beacon);
        var data = TradeMapSharedMarkerSavedData.get(helper.getLevel().getServer());
        String id = data.navigationMarkers().stream()
            .filter(marker -> marker.position().equals(beacon.getBlockPos())).findFirst().orElseThrow().markerId();
        helper.assertTrue(beacon.bindTo(core), "Beacon could not bind to core");
        helper.assertTrue(data.playerTradePoint(id) != null, "Bound tower did not publish trade-point data");
        helper.assertTrue(data.navigationMarkers().stream().noneMatch(marker -> marker.markerId().equals(id)),
            "Binding left both ordinary and trade-point marks visible");
        core.setOwner(java.util.UUID.randomUUID(), "Another Owner");
        helper.assertTrue(!beacon.toggleBeaconBroadcast(player), "Non-manager could edit bound tower");
        core.setOwner(player.getUUID(), "Owner");
        helper.assertTrue(beacon.toggleBeaconBroadcast(player), "Owner could not turn off bound broadcast");
        helper.assertTrue(!data.playerTradePoint(id).visibleTo(player.getUUID()), "Owner still sees disabled broadcast");
        beacon.unbind();
        helper.assertTrue(beacon.ownerId() == null && beacon.tradePointId() == null,
            "Unbinding retained ownership");
        helper.assertTrue(data.playerTradePoint(id) == null, "Unbinding retained a live trade-point broadcast");
        helper.assertTrue(data.navigationMarkers().stream()
            .anyMatch(marker -> marker.markerId().equals(id) && !marker.shared()),
            "Unbinding failed to restore an ordinary marker with broadcasting still off");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20,
              batch = "trade_map_table_cache")
    public static void tableCacheInvalidatesAcrossMemberRemoval(GameTestHelper helper) {
        BlockState state = ModBlocks.TRADE_MAP_TABLE.get().defaultBlockState()
            .setValue(TradeMapTableBlock.FACING, Direction.UP);
        for (int z = 0; z < 2; z++) {
            for (int x = 0; x < 2; x++) {
                helper.setBlock(TABLE_ORIGIN.offset(x, 0, z), state);
            }
        }
        TradeMapTableBlockEntity controller = helper.getBlockEntity(TABLE_ORIGIN);
        TradeMapTableBlockEntity other = helper.getBlockEntity(
            TABLE_ORIGIN.offset(1, 0, 1));
        helper.assertTrue(controller.resolveStructure().isPresent(),
            "Complete 2x2 chart table did not resolve");
        helper.assertTrue(other.resolveStructure().isPresent(),
            "Resolved chart-table component was not shared with its members");

        helper.destroyBlock(TABLE_ORIGIN.offset(1, 0, 1));
        helper.assertTrue(controller.resolveStructure().isEmpty(),
            "Removing a chart-table member left the shared cache valid");

        helper.setBlock(TABLE_ORIGIN.offset(1, 0, 1), state);
        helper.assertTrue(controller.resolveStructure().isPresent(),
            "Replacing a chart-table member did not invalidate the failed cache");
        helper.succeed();
    }
}
